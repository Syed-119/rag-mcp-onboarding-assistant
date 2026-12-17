package com.example.mcp;

import java.util.List;

final class TestProps {

    static final String API = "https://api.github.com";

    private TestProps() {}

    static GitHubProperties withToken(String token) {
        return new GitHubProperties(API, "octo", "docs", token, List.of("README.md", "CONTRIBUTING.md", "documentation/"), 5);
    }
}
