package com.example.mcp.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties("access")
public record AccessProperties(
        @NotEmpty List<String> allowedPaths,
        @DefaultValue("5") @Min(1) @Max(20) int maxIssueResults) {
}
