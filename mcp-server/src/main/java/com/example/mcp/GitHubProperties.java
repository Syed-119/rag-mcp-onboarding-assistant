package com.example.mcp;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties("github")
public record GitHubProperties(
        @DefaultValue("https://api.github.com") String apiUrl,
        String owner,
        String repo,
        @DefaultValue("") String token,
        @DefaultValue({"README.md", "CONTRIBUTING.md", "documentation/"}) List<String> allowedPaths,
        @DefaultValue("5") int maxIssueResults) {

    public boolean hasToken() {
        return token != null && !token.isBlank();
    }
}
