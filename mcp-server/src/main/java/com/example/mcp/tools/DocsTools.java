package com.example.mcp.tools;

import com.example.mcp.config.AccessProperties;
import com.example.mcp.exception.InvalidQueryException;
import com.example.mcp.model.FileContent;
import com.example.mcp.model.FileStatus;
import com.example.mcp.model.IssueSearchResult;
import com.example.mcp.model.IssueSummary;
import com.example.mcp.model.SourceFile;
import com.example.mcp.source.DocumentSource;
import com.example.mcp.validation.PathPolicy;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class DocsTools {

    static final int EXCERPT_LENGTH = 500;
    static final int MAX_QUERY_LENGTH = 200;
    private static final Pattern SEARCH_QUALIFIER = Pattern.compile("-?[A-Za-z_-]+:\\S*");

    private final DocumentSource source;
    private final PathPolicy paths;
    private final int maxIssues;

    public DocsTools(DocumentSource source, PathPolicy paths, AccessProperties access) {
        this.source = source;
        this.paths = paths;
        this.maxIssues = access.maxIssueResults();
    }

    @McpTool(name = "get_file_status", title = "Documentation file status", generateOutputSchema = true,
            description = "Current version identifier and last change date of a documentation file. "
                    + "Compare the version with the one recorded at indexing time to tell whether an indexed copy is stale.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public FileStatus getFileStatus(
            @McpToolParam(description = "Repository-relative path, e.g. documentation/modules/ROOT/pages/overview.adoc") String path) {
        String safe = paths.check(path);
        SourceFile file = source.file(safe);
        return new FileStatus(file.path(), file.version(), source.lastChangedAt(safe), file.url());
    }

    @McpTool(name = "get_file", title = "Read documentation file", generateOutputSchema = true,
            description = "Live text of a documentation file, with its version identifier and URL.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public FileContent getFile(
            @McpToolParam(description = "Repository-relative path, e.g. CONTRIBUTING.md") String path) {
        SourceFile file = source.file(paths.check(path));
        return new FileContent(file.path(), file.version(), file.text(), file.url());
    }

    @McpTool(name = "search_issues", title = "Search issues", generateOutputSchema = true,
            description = "Search the project's issues for recent discussion the documentation may not cover.",
            annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = true))
    public IssueSearchResult searchIssues(
            @McpToolParam(description = "Plain search words. Search qualifiers such as repo: are ignored.") String query,
            @McpToolParam(description = "Maximum number of results, capped by the server", required = false) Integer limit) {
        String terms = plainTerms(query);
        int count = limit == null ? maxIssues : Math.clamp(limit, 1, maxIssues);
        return new IssueSearchResult(source.searchIssues(terms, count).stream()
                .map(i -> new IssueSummary(i.number(), i.title(), i.state(), i.updatedAt(), i.url(), excerpt(i.body())))
                .toList());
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
}
