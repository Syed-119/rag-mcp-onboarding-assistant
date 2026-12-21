package com.example.rag.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("retrieval")
public record RetrievalProperties(
        @DefaultValue("VECTOR") Mode mode,
        @DefaultValue("8") @Min(1) int topK,
        @DefaultValue("20") @Min(1) int candidates,
        @DefaultValue("60") @Min(1) int rrfK) {

    public enum Mode { VECTOR, HYBRID }
}
