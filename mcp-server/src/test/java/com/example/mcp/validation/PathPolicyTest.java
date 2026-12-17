package com.example.mcp.validation;

import com.example.mcp.TestProps;
import com.example.mcp.exception.PathNotAllowedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PathPolicyTest {

    private final PathPolicy policy = new PathPolicy(TestProps.access());

    @ParameterizedTest
    @ValueSource(strings = {"README.md", "CONTRIBUTING.md", "documentation/modules/ROOT/pages/overview.adoc"})
    void allowsDocumentationFiles(String path) {
        assertThat(policy.check(path)).isEqualTo(path);
    }

    @Test
    void trimsSurroundingWhitespace() {
        assertThat(policy.check("  README.md ")).isEqualTo("README.md");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void requiresAPath(String path) {
        assertThatThrownBy(() -> policy.check(path)).isInstanceOf(PathNotAllowedException.class).hasMessageContaining("required");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../README.md",
            "documentation/../.github/workflows/ci.yml",
            "/etc/passwd",
            "documentation\\modules\\ROOT\\pages\\overview.adoc",
            "documentation//overview.adoc",
            "documentation/",
            "README.md%00",
            "https://example.com/README.md",
            ".github/workflows/ci.yml"})
    void rejectsPathsThatAreNotPlainRelativeFiles(String path) {
        assertThatThrownBy(() -> policy.check(path)).isInstanceOf(PathNotAllowedException.class).hasMessageContaining("not a plain");
    }

    @ParameterizedTest
    @ValueSource(strings = {"pom.xml", "src/main/java/App.java", "readme.md", "documentation-old/x.adoc"})
    void rejectsFilesOutsideTheAllowlist(String path) {
        assertThatThrownBy(() -> policy.check(path)).isInstanceOf(PathNotAllowedException.class).hasMessageContaining("outside");
    }
}
