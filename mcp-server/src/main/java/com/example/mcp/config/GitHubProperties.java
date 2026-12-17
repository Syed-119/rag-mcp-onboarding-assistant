package com.example.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("github")
public record GitHubProperties(
        @DefaultValue("https://api.github.com") String apiUrl,
        String owner,
        String repo,
        @DefaultValue("") String token) {

    public boolean hasToken() {
        return token != null && !token.isBlank();
    }
}
