package com.example.mcp.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class AccessPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(Config.class);

    @Configuration
    @EnableConfigurationProperties(AccessProperties.class)
    static class Config {
    }

    @Test
    void bindsTheConfiguredAllowlist() {
        runner.withPropertyValues("access.allowed-paths=docs/,README.md")
                .run(context -> {
                    AccessProperties access = context.getBean(AccessProperties.class);
                    assertThat(access.allowedPaths()).containsExactly("docs/", "README.md");
                    assertThat(access.maxIssueResults()).isEqualTo(5);
                });
    }

    @Test
    void refusesToStartWithoutAnAllowlist() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void refusesAnIssueLimitOutsideTheSafeRange() {
        runner.withPropertyValues("access.allowed-paths=README.md", "access.max-issue-results=500")
                .run(context -> assertThat(context).hasFailed());
    }
}
