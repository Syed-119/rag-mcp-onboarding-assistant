package com.example.rag.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("live")
public record LiveProperties(boolean enabled, @NotBlank String connection, @Min(0) @Max(5) int maxIssues) {
}
