package com.example.mcp;

import com.example.mcp.exception.InvalidQueryException;
import com.example.mcp.config.AccessProperties;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class GitHubTools {

    static final int EXCERPT_LENGTH = 500;
    static final int MAX_QUERY_LENGTH = 200;
    private static final Pattern SEARCH_QUALIFIER = Pattern.compile("-?[A-Za-z_-]+:\\S*");

    private final GitHubClient github;
    private final PathPolicy paths;
    private final int maxIssues;

    public GitHubTools(GitHubClient github, PathPolicy paths, AccessProperties access) {
        this.github = github;
        this.paths = paths;
        this.maxIssues = access.maxIssueResults();
    }

    @McpTool(name = "get_file_status",
            description = "Current blob SHA and last commit date of a documentation file in the repository. "
                    + "Compare the SHA with the one recorded at indexing time to tell whether an indexed copy is stale.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public FileStatus getFileStatus(
            @McpToolParam(description = "Repository-relative path, e.g. documentation/modules/ROOT/pages/overview.adoc") String path) {
        String safe = paths.check(path);
        GitHubClient.RepoFile file = github.file(safe);
        return new FileStatus(file.path(), file.sha(), github.lastCommitDate(safe), file.url());
    }

    @McpTool(name = "get_file",
            description = "Live text of a documentation file from the repository's default branch, with its blob SHA and URL.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public FileContent getFile(
            @McpToolParam(description = "Repository-relative path, e.g. CONTRIBUTING.md") String path) {
        GitHubClient.RepoFile file = github.file(paths.check(path));
        return new FileContent(file.path(), file.sha(), file.text(), file.url());
    }

    @McpTool(name = "search_issues",
            description = "Search the repository's issues for recent discussion the documentation may not cover.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public List<IssueSummary> searchIssues(
            @McpToolParam(description = "Plain search words. Search qualifiers such as repo: are ignored.") String query,
            @McpToolParam(description = "Maximum number of results, capped by the server", required = false) Integer limit) {
        String terms = plainTerms(query);
        int count = limit == null ? maxIssues : Math.clamp(limit, 1, maxIssues);
        return github.searchIssues(terms, count).stream()
                .map(i -> new IssueSummary(i.number(), i.title(), i.state(), i.updatedAt(), i.htmlUrl(), excerpt(i.body())))
                .toList();
    }

    static String plainTerms(String query) {
        if (query == null) {
            throw new InvalidQueryException("Search words are required");
        }
        String terms = Arrays.stream(query.strip().split("\\s+"))
                .filter(word -> !SEARCH_QUALIFIER.matcher(word).matches())
                .collect(Collectors.joining(" "));
        if (terms.isBlank()) {
            throw new InvalidQueryException("Search words are required");
        }
        return terms.length() > MAX_QUERY_LENGTH ? terms.substring(0, MAX_QUERY_LENGTH) : terms;
    }

    private static String excerpt(String body) {
        if (body == null) {
            return "";
        }
        String flat = body.strip();
        return flat.length() > EXCERPT_LENGTH ? flat.substring(0, EXCERPT_LENGTH) : flat;
    }

    public record FileStatus(String path, String sha, String lastCommitDate, String url) {}

    public record FileContent(String path, String sha, String text, String url) {}

    public record IssueSummary(int number, String title, String state, String updatedAt, String url, String excerpt) {}
}
