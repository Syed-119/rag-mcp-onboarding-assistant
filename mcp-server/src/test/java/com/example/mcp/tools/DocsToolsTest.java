package com.example.mcp.tools;

import com.example.mcp.TestProps;
import com.example.mcp.exception.InvalidQueryException;
import com.example.mcp.exception.PathNotAllowedException;
import com.example.mcp.model.FileStatus;
import com.example.mcp.model.IssueSummary;
import com.example.mcp.model.SourceFile;
import com.example.mcp.model.SourceIssue;
import com.example.mcp.validation.PathPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocsToolsTest {

    private FakeDocumentSource source;
    private DocsTools tools;

    @BeforeEach
    void setUp() {
        source = new FakeDocumentSource();
        tools = new DocsTools(source, new PathPolicy(TestProps.access()), TestProps.access());
    }

    @Test
    void fileStatusCombinesTheVersionWithTheLastChangeDate() {
        source.files.put("CONTRIBUTING.md", new SourceFile("CONTRIBUTING.md", "c0ffee", "Contributing", "https://example.com/CONTRIBUTING.md"));
        source.changedAt.put("CONTRIBUTING.md", "2026-12-01T10:00:00Z");

        FileStatus status = tools.getFileStatus("CONTRIBUTING.md");

        assertThat(status).isEqualTo(new FileStatus("CONTRIBUTING.md", "c0ffee", "2026-12-01T10:00:00Z", "https://example.com/CONTRIBUTING.md"));
    }

    @Test
    void getFileReturnsTheLiveText() {
        source.files.put("README.md", new SourceFile("README.md", "r2", "Build with ./gradlew build", "https://example.com/README.md"));

        assertThat(tools.getFile("README.md").text()).isEqualTo("Build with ./gradlew build");
    }

    @Test
    void refusesPathTraversalWithoutCallingTheSource() {
        assertThatThrownBy(() -> tools.getFile("documentation/../.github/workflows/ci.yml")).isInstanceOf(PathNotAllowedException.class);
        assertThatThrownBy(() -> tools.getFileStatus(".github/workflows/ci.yml")).isInstanceOf(PathNotAllowedException.class);
        assertThat(source.calls).isZero();
    }

    @Test
    void searchDropsQualifiersThatWouldWidenTheScope() {
        tools.searchIssues("repo:attacker/private org:other is:pr -repo:octo/docs extension registration", null);

        assertThat(source.searchedTerms).containsExactly("extension registration");
    }

    @Test
    void searchCapsTheNumberOfResults() {
        tools.searchIssues("timeout", 50);
        tools.searchIssues("timeout", 0);
        tools.searchIssues("timeout", null);

        assertThat(source.searchedLimits).containsExactly(5, 1, 5);
    }

    @Test
    void searchTrimsLongIssueBodiesToAnExcerpt() {
        source.issues.add(new SourceIssue(7, "Tags", "closed", "2026-11-01T00:00:00Z", "https://example.com/7", "x".repeat(DocsTools.EXCERPT_LENGTH + 100)));
        source.issues.add(new SourceIssue(8, "No body", "open", "2026-11-02T00:00:00Z", "https://example.com/8", null));

        List<IssueSummary> results = tools.searchIssues("tags", null).issues();

        assertThat(results.get(0).excerpt()).hasSize(DocsTools.EXCERPT_LENGTH);
        assertThat(results.get(1).excerpt()).isEmpty();
    }

    @Test
    void searchNeedsAtLeastOnePlainWord() {
        assertThatThrownBy(() -> tools.searchIssues("repo:octo/docs is:open", null)).isInstanceOf(InvalidQueryException.class);
        assertThatThrownBy(() -> tools.searchIssues(null, null)).isInstanceOf(InvalidQueryException.class);
        assertThat(source.calls).isZero();
    }

    @Test
    void searchShortensVeryLongQueries() {
        assertThat(DocsTools.plainTerms("word ".repeat(100))).hasSize(DocsTools.MAX_QUERY_LENGTH);
    }

    @Test
    void exposesExactlyThreeReadOnlyTools() {
        List<McpTool> declared = Arrays.stream(DocsTools.class.getDeclaredMethods())
                .map(m -> m.getAnnotation(McpTool.class))
                .filter(a -> a != null)
                .toList();

        assertThat(declared).extracting(McpTool::name)
                .containsExactlyInAnyOrder("get_file_status", "get_file", "search_issues");
        assertThat(declared).allSatisfy(tool -> {
            assertThat(tool.annotations().readOnlyHint()).isTrue();
            assertThat(tool.annotations().destructiveHint()).isFalse();
            assertThat(tool.generateOutputSchema()).isTrue();
            assertThat(tool.title()).isNotBlank();
        });
    }
}
