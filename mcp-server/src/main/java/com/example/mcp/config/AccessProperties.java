package com.example.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties("access")
public record AccessProperties(
        @DefaultValue({"README.md", "CONTRIBUTING.md", "documentation/"}) List<String> allowedPaths,
        @DefaultValue("5") int maxIssueResults) {
}
