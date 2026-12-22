package com.example.rag.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

@Validated
@ConfigurationProperties("evaluation")
public record EvaluationProperties(@NotNull Path questions, @NotNull Path outputDir, @NotNull Path readme) {
}
