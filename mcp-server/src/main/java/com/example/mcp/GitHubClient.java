package com.example.mcp;

import com.example.mcp.exception.DocumentSourceException;
import com.example.mcp.config.GitHubProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class GitHubClient {

    private final RestClient http;
    private final GitHubProperties props;
    private final Map<URI, Cached> cache = new ConcurrentHashMap<>();

    public GitHubClient(RestClient.Builder builder, GitHubProperties props) {
        this.props = props;
        this.http = builder
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeaders(h -> {
                    if (props.hasToken()) {
                        h.setBearerAuth(props.token());
                    }
                })
                .build();
    }

    public RepoFile file(String path) {
        URI uri = repoUri().pathSegment("contents").pathSegment(path.split("/")).build().encode().toUri();
        Content content = get(uri, Content.class, "file " + path);
        if (!"file".equals(content.type()) || content.content() == null) {
            throw new DocumentSourceException("Not a file: " + path);
        }
        String text = new String(Base64.getMimeDecoder().decode(content.content()), StandardCharsets.UTF_8);
        return new RepoFile(content.path(), content.sha(), text, content.htmlUrl());
    }

    public String lastCommitDate(String path) {
        URI uri = repoUri().pathSegment("commits")
                .queryParam("path", "{path}")
                .queryParam("per_page", 1)
                .encode().buildAndExpand(path).toUri();
        Commit[] commits = get(uri, Commit[].class, "history of " + path);
        return commits.length == 0 ? null : commits[0].commit().committer().date();
    }

    public List<Issue> searchIssues(String terms, int limit) {
        String q = "repo:" + props.owner() + "/" + props.repo() + " is:issue " + terms;
        URI uri = UriComponentsBuilder.fromUriString(props.apiUrl())
                .pathSegment("search", "issues")
                .queryParam("q", "{q}")
                .queryParam("per_page", limit)
                .encode().buildAndExpand(q).toUri();
        return get(uri, SearchResult.class, "issue search").items();
    }

    private UriComponentsBuilder repoUri() {
        return UriComponentsBuilder.fromUriString(props.apiUrl()).pathSegment("repos", props.owner(), props.repo());
    }

    private <T> T get(URI uri, Class<T> type, String what) {
        Cached cached = cache.get(uri);
        return http.get().uri(uri)
                .headers(h -> {
                    if (cached != null) {
                        h.setIfNoneMatch(cached.etag());
                    }
                })
                .exchange((request, response) -> {
                    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED) && cached != null) {
                        return type.cast(cached.body());
                    }
                    if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                        throw new DocumentSourceException("Not found on GitHub: " + what);
                    }
                    if (response.getStatusCode().isError()) {
                        throw new DocumentSourceException("GitHub returned " + response.getStatusCode().value() + " for " + what);
                    }
                    T body = response.bodyTo(type);
                    String etag = response.getHeaders().getETag();
                    if (etag != null && body != null) {
                        cache.put(uri, new Cached(etag, body));
                    }
                    return body;
                });
    }

    private record Cached(String etag, Object body) {}

    public record RepoFile(String path, String sha, String text, String url) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(String type, String path, String sha, String content, @JsonProperty("html_url") String htmlUrl) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Commit(CommitDetail commit) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CommitDetail(Signature committer) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Signature(String date) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResult(List<Issue> items) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Issue(int number, String title, String state,
                        @JsonProperty("updated_at") String updatedAt,
                        @JsonProperty("html_url") String htmlUrl,
                        String body) {}
}
