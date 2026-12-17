package com.example.mcp.source;

import com.example.mcp.config.GitHubProperties;
import com.example.mcp.exception.DocumentSourceException;
import com.example.mcp.model.SourceFile;
import com.example.mcp.model.SourceIssue;
import com.example.mcp.model.dto.GitHubCommitResponse;
import com.example.mcp.model.dto.GitHubContentResponse;
import com.example.mcp.model.dto.GitHubIssueSearchResponse;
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
public class GitHubDocumentSource implements DocumentSource {

    private final RestClient http;
    private final GitHubProperties props;
    private final Map<URI, Cached> cache = new ConcurrentHashMap<>();

    public GitHubDocumentSource(RestClient.Builder builder, GitHubProperties props) {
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

    @Override
    public SourceFile file(String path) {
        URI uri = repoUri().pathSegment("contents").pathSegment(path.split("/")).build().encode().toUri();
        GitHubContentResponse content = get(uri, GitHubContentResponse.class, "file " + path);
        if (!"file".equals(content.type()) || content.content() == null) {
            throw new DocumentSourceException("Not a file: " + path);
        }
        String text = new String(Base64.getMimeDecoder().decode(content.content()), StandardCharsets.UTF_8);
        return new SourceFile(content.path(), content.sha(), text, content.htmlUrl());
    }

    @Override
    public String lastChangedAt(String path) {
        URI uri = repoUri().pathSegment("commits")
                .queryParam("path", "{path}")
                .queryParam("per_page", 1)
                .encode().buildAndExpand(path).toUri();
        GitHubCommitResponse[] commits = get(uri, GitHubCommitResponse[].class, "history of " + path);
        return commits.length == 0 ? null : commits[0].commit().committer().date();
    }

    @Override
    public List<SourceIssue> searchIssues(String terms, int limit) {
        String q = "repo:" + props.owner() + "/" + props.repo() + " is:issue " + terms;
        URI uri = UriComponentsBuilder.fromUriString(props.apiUrl())
                .pathSegment("search", "issues")
                .queryParam("q", "{q}")
                .queryParam("per_page", limit)
                .encode().buildAndExpand(q).toUri();
        return get(uri, GitHubIssueSearchResponse.class, "issue search").items().stream()
                .map(i -> new SourceIssue(i.number(), i.title(), i.state(), i.updatedAt(), i.htmlUrl(), i.body()))
                .toList();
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

    private record Cached(String etag, Object body) {
    }
}
