package com.example.mcp;

import com.example.mcp.config.AccessProperties;
import com.example.mcp.config.GitHubProperties;
import java.util.List;

final class TestProps {

    static final String API = "https://api.github.com";

    private TestProps() {}

    static GitHubProperties github(String token) {
        return new GitHubProperties(API, "octo", "docs", token);
    }

    static AccessProperties access() {
        return new AccessProperties(List.of("README.md", "CONTRIBUTING.md", "documentation/"), 5);
    }
}
