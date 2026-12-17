# docs MCP server

A read-only [Model Context Protocol](https://modelcontextprotocol.io/) server that gives an MCP client live access to one repository's documentation and issues. The RAG assistant uses it to check whether an indexed document has changed since indexing, fetch the current version when it has, and pull in recent issue discussion the docs do not cover.

## Tools

| Tool | Input | Returns |
| --- | --- | --- |
| `get_file_status` | `path` | version identifier, last change date, URL |
| `get_file` | `path` | file text, version identifier, URL |
| `search_issues` | `query`, optional `limit` | number, title, state, updated date, URL, first 500 characters of the body |

Every tool has a title and an output schema, and returns structured JSON alongside the text result, so clients can validate what comes back. Every tool is also declared with `readOnlyHint: true` and `destructiveHint: false`. The MCP specification treats these hints as untrusted by clients, so the real guarantees are server-side: no tool can create, change or delete anything at the source.

## Design

The tools depend on a `DocumentSource` interface, not on any one hosting provider. GitHub is the first implementation. Supporting GitLab, Bitbucket or Confluence means adding another `DocumentSource` and leaves the tools, validation and tests unchanged.

```
tools/DocsTools  ──>  validation/PathPolicy
       │
       └──>  source/DocumentSource  <──  source/GitHubDocumentSource  ──>  GitHub REST API
```

| Package | Contents |
| --- | --- |
| `config` | `GitHubProperties` (connection) and `AccessProperties` (allowlist and limits), bound as immutable, validated records |
| `exception` | `DocumentSourceException`, `PathNotAllowedException`, `InvalidQueryException` |
| `model` | Provider-neutral records (`SourceFile`, `SourceIssue`) and tool outputs (`FileStatus`, `FileContent`, `IssueSummary`) |
| `model/dto` | GitHub API response shapes, one file per response |
| `source` | `DocumentSource` and its GitHub implementation |
| `tools` | The MCP tools |
| `validation` | `PathPolicy` |

### GitHub implementation

| Tool | GitHub REST call |
| --- | --- |
| `get_file_status` | `GET /repos/{owner}/{repo}/contents/{path}` and `GET /repos/{owner}/{repo}/commits?path={path}&per_page=1` |
| `get_file` | `GET /repos/{owner}/{repo}/contents/{path}` |
| `search_issues` | `GET /search/issues?q=repo:{owner}/{repo} is:issue {query}` |

For GitHub the version identifier is the Git blob SHA.

## Safeguards

- **One repository only.** The owner and repository come from server configuration, never from the client. Search qualifiers in a query (`repo:`, `org:`, `is:` and so on) are dropped, so a query cannot widen the search to other repositories.
- **Documentation paths only.** `PathPolicy` accepts plain relative paths under an allowlist taken from configuration. The server refuses to start without one. Traversal (`..`), absolute paths, hidden folders such as `.github/` and anything else outside the allowlist are refused before any request is made.
- **Bounded output.** At most 5 issues per search, issue bodies cut to 500 characters, queries cut to 200 characters.
- **Separate token variable.** The token is read from `GITHUB_DOCS_TOKEN`, not `GITHUB_TOKEN`, so a broad token already in the environment is never picked up by accident. Use a fine-grained token with read-only Contents and Issues access to the one repository.
- **Conditional requests.** Responses are cached with their ETag and revalidated with `If-None-Match`. A `304 Not Modified` reuses the cached copy and does not count against GitHub's rate limit.

## Build and run

Requires Java 21 and Maven.

```bash
cd mcp-server
mvn verify
java -jar target/docs-mcp-server-0.1.0.jar
```

The server talks MCP over stdio, so it is normally started by an MCP client rather than by hand. Logs go to `docs-mcp-server.log` in the system temp folder because stdout carries the protocol.

| Variable | Default | Purpose |
| --- | --- | --- |
| `GITHUB_OWNER` | `junit-team` | Repository owner |
| `GITHUB_REPO` | `junit-framework` | Repository name |
| `GITHUB_DOCS_TOKEN` | empty | Fine-grained read-only token. Without one, GitHub allows 60 unauthenticated requests an hour. |
| `DOCS_ALLOWED_PATHS` | `README.md,CONTRIBUTING.md,documentation/` | Comma-separated files and folders (ending in `/`) the tools may read. The default matches the JUnit repository layout. |

## Use it from another MCP client

Because it is a standard MCP server, any MCP client can use it. For example, to add it to Claude Code:

```bash
claude mcp add repo-docs \
  -e GITHUB_OWNER=<owner> -e GITHUB_REPO=<repo> -e GITHUB_DOCS_TOKEN=<token> \
  -- java -jar /absolute/path/to/mcp-server/target/docs-mcp-server-0.1.0.jar
```

## Tests

`mvn test` runs 40 unit tests. `GitHubDocumentSourceTest` runs against a mocked GitHub API and covers base64 decoding, the token and API version headers, ETag revalidation, error handling and repository scoping. `DocsToolsTest` runs the tools against an in-memory `DocumentSource`, so it needs no network and covers query cleaning, result caps, excerpts and the read-only tool contract. `PathPolicyTest` covers the allowlist. `AccessPropertiesTest` checks the server refuses to start without an allowlist or with an unsafe issue limit.

## Alignment with MCP guidance

| Guidance | Source | Status |
| --- | --- | --- |
| Annotation-based tools with `spring-ai-starter-mcp-server` | Spring AI MCP server docs | Done |
| No console output on stdio, logs to a file | Spring AI MCP server docs | Done |
| Runtime exceptions returned to the model as `isError` results | Spring AI MCP annotations docs, MCP tools spec | Done |
| Output schemas and structured content for non-primitive results | Spring AI MCP annotations docs, MCP tools spec | Done |
| Servers MUST validate all tool inputs | MCP tools spec | Done (`PathPolicy`, query cleaning) |
| Servers MUST implement proper access controls | MCP tools spec | Done (fixed repository, allowlist, read-only token) |
| Servers MUST rate limit tool invocations | MCP tools spec | Planned (#21) |
| Servers MUST sanitize tool outputs | MCP tools spec | Partly done (length caps). Personal data redaction in #14, untrusted content marking in #12 |
| MUST NOT accept tokens not issued to the server (no token passthrough) | MCP security best practices | Done (token only from server environment) |
| Local servers SHOULD use stdio to limit access to the client | MCP security best practices | Done |
| Minimal token scopes | MCP security best practices | Planned (#13) |
