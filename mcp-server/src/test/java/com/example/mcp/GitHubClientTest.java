package com.example.mcp;

import com.example.mcp.exception.DocumentSourceException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.RequestMatcher;
import org.springframework.web.client.RestClient;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubClientTest {

    private static final String CONTENTS = TestProps.API + "/repos/octo/docs/contents/";

    private MockRestServiceServer server;

    private GitHubClient client(String token) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        return new GitHubClient(builder, TestProps.github(token));
    }

    static String fileJson(String path, String sha, String text) {
        String encoded = Base64.getMimeEncoder(20, "\n".getBytes()).encodeToString(text.getBytes(StandardCharsets.UTF_8));
        return """
                {"type":"file","path":"%s","sha":"%s","content":"%s","html_url":"https://github.com/octo/docs/blob/main/%s"}
                """.formatted(path, sha, encoded.replace("\n", "\\n"), path);
    }

    static RequestMatcher decodedQuery(String expected) {
        return request -> assertThat(URLDecoder.decode(request.getURI().getRawQuery(), StandardCharsets.UTF_8)).isEqualTo(expected);
    }

    @Test
    void decodesFileTextAndSendsTokenAndApiVersion() {
        GitHubClient github = client("secret");
        server.expect(requestTo(CONTENTS + "documentation/pages/overview.adoc"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer secret"))
                .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
                .andRespond(withSuccess(fileJson("documentation/pages/overview.adoc", "abc123", "= Overview\nJUnit 5 is..."), APPLICATION_JSON));

        GitHubClient.RepoFile file = github.file("documentation/pages/overview.adoc");

        assertThat(file.sha()).isEqualTo("abc123");
        assertThat(file.text()).isEqualTo("= Overview\nJUnit 5 is...");
        assertThat(file.url()).isEqualTo("https://github.com/octo/docs/blob/main/documentation/pages/overview.adoc");
        server.verify();
    }

    @Test
    void sendsNoAuthorizationHeaderWithoutAToken() {
        GitHubClient github = client("");
        server.expect(requestTo(CONTENTS + "README.md"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess(fileJson("README.md", "r1", "readme"), APPLICATION_JSON));

        github.file("README.md");

        server.verify();
    }

    @Test
    void reusesTheCachedFileWhenGitHubAnswersNotModified() {
        GitHubClient github = client("secret");
        HttpHeaders etag = new HttpHeaders();
        etag.setETag("\"v1\"");
        server.expect(requestTo(CONTENTS + "README.md"))
                .andExpect(headerDoesNotExist(HttpHeaders.IF_NONE_MATCH))
                .andRespond(withSuccess(fileJson("README.md", "r1", "cached text"), APPLICATION_JSON).headers(etag));
        server.expect(requestTo(CONTENTS + "README.md"))
                .andExpect(header(HttpHeaders.IF_NONE_MATCH, "\"v1\""))
                .andRespond(withStatus(HttpStatus.NOT_MODIFIED));

        GitHubClient.RepoFile first = github.file("README.md");
        GitHubClient.RepoFile second = github.file("README.md");

        assertThat(second).isEqualTo(first);
        assertThat(second.text()).isEqualTo("cached text");
        server.verify();
    }

    @Test
    void reportsMissingFiles() {
        GitHubClient github = client("secret");
        server.expect(requestTo(CONTENTS + "README.md")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> github.file("README.md"))
                .isInstanceOf(DocumentSourceException.class)
                .hasMessage("Not found on GitHub: file README.md");
    }

    @Test
    void refusesEntriesThatAreNotFiles() {
        GitHubClient github = client("secret");
        server.expect(requestTo(CONTENTS + "README.md"))
                .andRespond(withSuccess("{\"type\":\"submodule\",\"path\":\"README.md\",\"sha\":\"s1\"}", APPLICATION_JSON));

        assertThatThrownBy(() -> github.file("README.md")).isInstanceOf(DocumentSourceException.class).hasMessage("Not a file: README.md");
    }

    @Test
    void readsTheLatestCommitDateForAPath() {
        GitHubClient github = client("secret");
        server.expect(requestTo(TestProps.API + "/repos/octo/docs/commits?path=CONTRIBUTING.md&per_page=1"))
                .andRespond(withSuccess("[{\"commit\":{\"committer\":{\"date\":\"2026-12-01T10:00:00Z\"}}}]", APPLICATION_JSON));

        assertThat(github.lastCommitDate("CONTRIBUTING.md")).isEqualTo("2026-12-01T10:00:00Z");
    }

    @Test
    void returnsNoDateForAPathWithNoHistory() {
        GitHubClient github = client("secret");
        server.expect(requestTo(TestProps.API + "/repos/octo/docs/commits?path=README.md&per_page=1"))
                .andRespond(withSuccess("[]", APPLICATION_JSON));

        assertThat(github.lastCommitDate("README.md")).isNull();
    }

    @Test
    void scopesIssueSearchToTheConfiguredRepository() {
        GitHubClient github = client("secret");
        server.expect(request -> assertThat(request.getURI().getPath()).isEqualTo("/search/issues"))
                .andExpect(decodedQuery("q=repo:octo/docs is:issue flaky test&per_page=3"))
                .andRespond(withSuccess("""
                        {"items":[{"number":42,"title":"Flaky test on CI","state":"open",
                        "updated_at":"2026-12-10T09:00:00Z","html_url":"https://github.com/octo/docs/issues/42","body":"Seen twice"}]}
                        """, APPLICATION_JSON));

        assertThat(github.searchIssues("flaky test", 3))
                .containsExactly(new GitHubClient.Issue(42, "Flaky test on CI", "open", "2026-12-10T09:00:00Z",
                        "https://github.com/octo/docs/issues/42", "Seen twice"));
    }
}
