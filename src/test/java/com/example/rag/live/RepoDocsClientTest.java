package com.example.rag.live;

import com.example.rag.config.LiveProperties;
import com.example.rag.model.LiveFileStatus;
import com.example.rag.model.LiveIssue;
import com.example.rag.model.ToolResult;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RepoDocsClientTest {

    private static final String VERSION = "9b55ecff3a43b8571f6f76d5f41dd39708891c68";

    private final McpSyncClient mcp = mock(McpSyncClient.class);
    private final RepoDocsClient client = new RepoDocsClient(List.of(mcp), new LiveProperties(true, "repo-docs", 3));

    @BeforeEach
    void setUp() {
        when(mcp.getClientInfo()).thenReturn(new Implementation("rag-mcp-onboarding-assistant - repo-docs", "1.0.0"));
        when(mcp.isInitialized()).thenReturn(true);
    }

    private void respond(Object structured) {
        when(mcp.callTool(any(CallToolRequest.class))).thenReturn(CallToolResult.builder().structuredContent(structured).isError(false).build());
    }

    @Test
    void readsAValidFileStatus() {
        respond(Map.of("path", "README.md", "version", VERSION, "lastChangedAt", "2026-11-15T08:59:20Z", "url", "https://github.com/junit-team/junit-framework/blob/main/README.md"));

        ToolResult<LiveFileStatus> result = client.fileStatus("README.md");

        assertThat(result.value()).map(LiveFileStatus::version).hasValue(VERSION);
        assertThat(result.call().tool()).isEqualTo(RepoDocsClient.FILE_STATUS);
        assertThat(result.call().outcome()).isEqualTo(RepoDocsClient.OK);
    }

    @Test
    void rejectsAStatusForADifferentPath() {
        respond(Map.of("path", "CONTRIBUTING.md", "version", VERSION));

        ToolResult<LiveFileStatus> result = client.fileStatus("README.md");

        assertThat(result.value()).isEmpty();
        assertThat(result.call().outcome()).startsWith("rejected");
    }

    @Test
    void rejectsAVersionThatIsNotAGitSha() {
        respond(Map.of("path", "README.md", "version", "latest"));

        assertThat(client.fileStatus("README.md").value()).isEmpty();
    }

    @Test
    void rejectsIssuesThatAreNotGitHubIssueLinks() {
        respond(Map.of("issues", List.of(Map.of("number", 1, "title", "t", "url", "https://evil.example/issues/1"))));

        assertThat(client.searchIssues("extension", 3).value()).isEmpty();
    }

    @Test
    void readsIssues() {
        respond(Map.of("issues", List.of(Map.of("number", 4322, "title", "Timeout", "state", "open", "updatedAt", "2025-02-17T17:40:10Z",
                "url", "https://github.com/junit-team/junit-framework/issues/4322", "excerpt", "flaky"))));

        assertThat(client.searchIssues("timeout", 3).value()).hasValueSatisfying(issues ->
                assertThat(issues).extracting(LiveIssue::number).containsExactly(4322));
    }

    @Test
    void recordsToolErrorsWithoutThrowing() {
        when(mcp.callTool(any(CallToolRequest.class))).thenReturn(CallToolResult.builder()
                .addContent(new TextContent("Path is outside the documentation this server may read: pom.xml")).isError(true).build());

        ToolResult<LiveFileStatus> result = client.fileStatus("pom.xml");

        assertThat(result.value()).isEmpty();
        assertThat(result.call().outcome()).isEqualTo("error: Path is outside the documentation this server may read: pom.xml");
    }

    @Test
    void recordsAnUnreachableServerWithoutThrowing() {
        when(mcp.callTool(any(CallToolRequest.class))).thenThrow(new IllegalStateException("timeout"));

        assertThat(client.file("README.md").call().outcome()).isEqualTo("failed: timeout");
    }

    @Test
    void startsTheServerOnFirstUseOnly() {
        when(mcp.isInitialized()).thenReturn(false, true);
        respond(Map.of("path", "README.md", "version", VERSION));

        client.fileStatus("README.md");
        client.fileStatus("README.md");

        verify(mcp, times(1)).initialize();
    }

    @Test
    void reportsAMissingConnection() {
        RepoDocsClient none = new RepoDocsClient(List.of(), new LiveProperties(true, "repo-docs", 3));

        assertThat(none.fileStatus("README.md").call().outcome()).isEqualTo("failed: No MCP connection named repo-docs");
        verify(mcp, never()).callTool(any(CallToolRequest.class));
    }
}
