package com.example.mcp;

import com.example.mcp.config.AccessProperties;
import com.example.mcp.config.GitHubProperties;
import java.util.List;

public final class TestProps {

    public static final String API = "https://api.github.com";

    private TestProps() {}

    public static GitHubProperties github(String token) {
        return new GitHubProperties(API, "octo", "docs", token);
    }

    public static AccessProperties access() {
        return new AccessProperties(List.of("README.md", "CONTRIBUTING.md", "documentation/"), 5);
    }
}
