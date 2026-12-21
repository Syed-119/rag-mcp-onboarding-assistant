package com.example.rag.config;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("pricing")
public record PricingProperties(
        @PositiveOrZero double inputUsdPerMillionTokens,
        @PositiveOrZero double outputUsdPerMillionTokens) {

    private static final double TOKENS_PER_MILLION = 1_000_000.0;

    public double costUsd(long inputTokens, long outputTokens) {
        return (inputTokens * inputUsdPerMillionTokens + outputTokens * outputUsdPerMillionTokens) / TOKENS_PER_MILLION;
    }
}
