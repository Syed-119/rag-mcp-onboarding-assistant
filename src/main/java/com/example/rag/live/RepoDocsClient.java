package com.example.rag.live;

import com.example.rag.config.LiveProperties;
import com.example.rag.exception.LiveSourceUnavailableException;
import com.example.rag.model.LiveFile;
import com.example.rag.model.LiveFileStatus;
import com.example.rag.model.LiveIssue;
import com.example.rag.model.ToolCall;
import com.example.rag.model.ToolResult;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class RepoDocsClient {

    public static final String FILE_STATUS = "get_file_status";
    public static final String FILE = "get_file";
    public static final String SEARCH_ISSUES = "search_issues";
    static final String OK = "ok";
    private static final Pattern GIT_VERSION = Pattern.compile("[0-9a-f]{40}");
    private static final String GITHUB_ISSUE_URL = "https://github.com/[^/]+/[^/]+/issues/\\d+";

    private final List<McpSyncClient> clients;
    private final LiveProperties live;
    private final JsonMapper json = JsonMapper.builder().build();

    private record IssueList(List<LiveIssue> issues) {}

    public ToolResult<LiveFileStatus> fileStatus(String path) {
        return call(FILE_STATUS, path, Map.of("path", path), LiveFileStatus.class,
                s -> path.equals(s.path()) && isGitVersion(s.version()));
    }

    public ToolResult<LiveFile> file(String path) {
        return call(FILE, path, Map.of("path", path), LiveFile.class,
                f -> path.equals(f.path()) && isGitVersion(f.version()) && f.text() != null);
    }

    public ToolResult<List<LiveIssue>> searchIssues(String query, int limit) {
        ToolResult<IssueList> result = call(SEARCH_ISSUES, query, Map.of("query", query, "limit", limit), IssueList.class,
                list -> list.issues() != null && list.issues().stream().allMatch(i -> i.url() != null && i.url().matches(GITHUB_ISSUE_URL)));
        return new ToolResult<>(result.value().map(IssueList::issues), result.call());
    }

    private <T> ToolResult<T> call(String tool, String argument, Map<String, Object> args, Class<T> type, Predicate<T> valid) {
        long start = System.nanoTime();
        try {
            CallToolResult result = client().callTool(new CallToolRequest(tool, args));
            if (Boolean.TRUE.equals(result.isError())) {
                return failed(tool, argument, "error: " + errorText(result), start);
            }
            T value = json.convertValue(result.structuredContent(), type);
            if (value == null || !valid.test(value)) {
                return failed(tool, argument, "rejected: unexpected result", start);
            }
            return new ToolResult<>(Optional.of(value), record(tool, argument, OK, start));
        } catch (RuntimeException e) {
            return failed(tool, argument, "failed: " + e.getMessage(), start);
        }
    }

    private synchronized McpSyncClient client() {
        McpSyncClient client = clients.stream()
                .filter(c -> c.getClientInfo().name().endsWith(live.connection()))
                .findFirst()
                .or(() -> clients.size() == 1 ? Optional.of(clients.getFirst()) : Optional.empty())
                .orElseThrow(() -> new LiveSourceUnavailableException("No MCP connection named " + live.connection()));
        if (!client.isInitialized()) {
            client.initialize();
        }
        return client;
    }

    private static boolean isGitVersion(String version) {
        return version != null && GIT_VERSION.matcher(version).matches();
    }

    private static String errorText(CallToolResult result) {
        return result.content().stream()
                .filter(TextContent.class::isInstance)
                .map(c -> ((TextContent) c).text())
                .findFirst()
                .orElse("no detail");
    }

    private <T> ToolResult<T> failed(String tool, String argument, String outcome, long start) {
        return new ToolResult<>(Optional.empty(), record(tool, argument, outcome, start));
    }

    private ToolCall record(String tool, String argument, String outcome, long start) {
        ToolCall call = new ToolCall(tool, argument, outcome, (System.nanoTime() - start) / 1_000_000);
        log.info("mcp {}({}) -> {} in {} ms", call.tool(), call.argument(), call.outcome(), call.millis());
        return call;
    }
}
