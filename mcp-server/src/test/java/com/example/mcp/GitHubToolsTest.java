package com.example.mcp;

import com.example.mcp.exception.PathNotAllowedException;
import com.example.mcp.exception.InvalidQueryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.List;

import static com.example.mcp.GitHubClientTest.decodedQuery;
import static com.example.mcp.GitHubClientTest.fileJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubToolsTest {

    private MockRestServiceServer server;
    private GitHubTools tools;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        tools = new GitHubTools(new GitHubClient(builder, TestProps.github("secret")), new PathPolicy(TestProps.access()), TestProps.access());
    }

    private void expectSearch(String decodedQuery, String itemsJson) {
        server.expect(request -> assertThat(request.getURI().getPath()).isEqualTo("/search/issues"))
                .andExpect(decodedQuery(decodedQuery))
                .andRespond(withSuccess("{\"items\":" + itemsJson + "}", APPLICATION_JSON));
    }

    @Test
    void fileStatusCombinesTheBlobShaWithTheLastCommitDate() {
        server.expect(requestTo(TestProps.API + "/repos/octo/docs/contents/CONTRIBUTING.md"))
                .andRespond(withSuccess(fileJson("CONTRIBUTING.md", "c0ffee", "Contributing"), APPLICATION_JSON));
        server.expect(requestTo(TestProps.API + "/repos/octo/docs/commits?path=CONTRIBUTING.md&per_page=1"))
                .andRespond(withSuccess("[{\"commit\":{\"committer\":{\"date\":\"2026-12-01T10:00:00Z\"}}}]", APPLICATION_JSON));

        GitHubTools.FileStatus status = tools.getFileStatus("CONTRIBUTING.md");

        assertThat(status).isEqualTo(new GitHubTools.FileStatus("CONTRIBUTING.md", "c0ffee", "2026-12-01T10:00:00Z",
                "https://github.com/octo/docs/blob/main/CONTRIBUTING.md"));
    }

    @Test
    void getFileReturnsTheLiveText() {
        server.expect(requestTo(TestProps.API + "/repos/octo/docs/contents/README.md"))
                .andRespond(withSuccess(fileJson("README.md", "r2", "Build with ./gradlew build"), APPLICATION_JSON));

        assertThat(tools.getFile("README.md").text()).isEqualTo("Build with ./gradlew build");
    }

    @Test
    void refusesPathTraversalWithoutCallingGitHub() {
        assertThatThrownBy(() -> tools.getFile("documentation/../.github/workflows/ci.yml")).isInstanceOf(PathNotAllowedException.class);
        assertThatThrownBy(() -> tools.getFileStatus(".github/workflows/ci.yml")).isInstanceOf(PathNotAllowedException.class);
        server.verify();
    }

    @Test
    void searchIgnoresQualifiersThatWouldWidenTheScope() {
        expectSearch("q=repo:octo/docs is:issue extension registration&per_page=5", "[]");

        tools.searchIssues("repo:attacker/private org:other is:pr -repo:octo/docs extension registration", null);

        server.verify();
    }

    @Test
    void searchCapsTheNumberOfResults() {
        expectSearch("q=repo:octo/docs is:issue timeout&per_page=5", "[]");
        expectSearch("q=repo:octo/docs is:issue timeout&per_page=1", "[]");

        tools.searchIssues("timeout", 50);
        tools.searchIssues("timeout", 0);

        server.verify();
    }

    @Test
    void searchTrimsLongIssueBodiesToAnExcerpt() {
        String longBody = "x".repeat(GitHubTools.EXCERPT_LENGTH + 100);
        expectSearch("q=repo:octo/docs is:issue tags&per_page=5", """
                [{"number":7,"title":"Tags","state":"closed","updated_at":"2026-11-01T00:00:00Z",
                "html_url":"https://github.com/octo/docs/issues/7","body":"%s"},
                {"number":8,"title":"No body","state":"open","updated_at":"2026-11-02T00:00:00Z",
                "html_url":"https://github.com/octo/docs/issues/8","body":null}]
                """.formatted(longBody));

        List<GitHubTools.IssueSummary> results = tools.searchIssues("tags", null);

        assertThat(results.get(0).excerpt()).hasSize(GitHubTools.EXCERPT_LENGTH);
        assertThat(results.get(1).excerpt()).isEmpty();
    }

    @Test
    void searchNeedsAtLeastOnePlainWord() {
        assertThatThrownBy(() -> tools.searchIssues("repo:octo/docs is:open", null)).isInstanceOf(InvalidQueryException.class);
        assertThatThrownBy(() -> tools.searchIssues(null, null)).isInstanceOf(InvalidQueryException.class);
        server.verify();
    }

    @Test
    void searchShortensVeryLongQueries() {
        assertThat(GitHubTools.plainTerms("word ".repeat(100))).hasSize(GitHubTools.MAX_QUERY_LENGTH);
    }

    @Test
    void exposesExactlyThreeReadOnlyTools() {
        List<McpTool> declared = Arrays.stream(GitHubTools.class.getDeclaredMethods())
                .map(m -> m.getAnnotation(McpTool.class))
                .filter(a -> a != null)
                .toList();

        assertThat(declared).extracting(McpTool::name)
                .containsExactlyInAnyOrder("get_file_status", "get_file", "search_issues");
        assertThat(declared).allSatisfy(tool -> {
            assertThat(tool.annotations().readOnlyHint()).isTrue();
            assertThat(tool.annotations().destructiveHint()).isFalse();
        });
    }
}
