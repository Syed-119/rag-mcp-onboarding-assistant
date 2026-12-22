package com.example.rag.cli;

import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.model.Answer;
import com.example.rag.model.LiveContext;
import com.example.rag.model.LiveIssue;
import com.example.rag.model.RefreshedFile;
import com.example.rag.model.ToolCall;
import com.example.rag.model.AskResult;
import com.example.rag.model.IndexStats;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConsoleViewTest {

    private final ConsoleView view = new ConsoleView(messages(), new PricingProperties(0.10, 0.50));
    private final ByteArrayOutputStream captured = new ByteArrayOutputStream();
    private PrintStream original;

    private static ResourceBundleMessageSource messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
        return source;
    }

    @BeforeEach
    void captureOutput() {
        original = System.out;
        System.setOut(new PrintStream(captured, true));
    }

    @AfterEach
    void restoreOutput() {
        System.setOut(original);
    }

    @Test
    void showsAnAnswerWithItsSourcesAndCost() {
        Answer answer = new Answer("Run ./gradlew build (source: README.md :: Building from Source)\n", List.of(), 5000, 300, "", LiveContext.indexedOnly(List.of()));

        view.answer(new AskResult("How do I build JUnit?", answer, List.of("README.md"), Citations.RESOLVED, 0.00065));

        assertThat(captured.toString()).isEqualTo("""
                Question: How do I build JUnit?

                Run ./gradlew build (source: README.md :: Building from Source)

                Sources: README.md
                Citation check: yes
                Tokens: 5000 in, 300 out, cost $0.0007
                Live checks: off, answered from the indexed copy
                """);
    }

    @Test
    void printsNumbersWithoutThousandsSeparators() {
        view.indexed(new IndexStats(1820, 69));

        assertThat(captured.toString()).isEqualTo("Indexed 1820 chunks from 69 corpus files.\n\n");
    }

    @Test
    void saysSoWhenAnAnswerHasNoSources() {
        Answer answer = new Answer("I don't know based on the provided documentation.", List.of(), 10, 5, "", LiveContext.indexedOnly(List.of()));

        view.answer(new AskResult("q", answer, List.of(), Citations.NONE_FOUND, 0));

        assertThat(captured.toString()).contains("Sources: (none)").contains("Citation check: NO — no citations found");
    }

    @Test
    void summarisesTheLiveChecks() {
        LiveContext live = new LiveContext(List.of(),
                List.of(new LiveIssue(4322, "Timeout on CI", "open", "2025-02-17", "https://github.com/o/r/issues/4322", "x")),
                List.of(new RefreshedFile("README.md", "b6b7d6910396c8dd6ddf04d1ff2f5f5f0e686265", "9b55ecff3a43b8571f6f76d5f41dd39708891c68")),
                List.of(new ToolCall("get_file_status", "README.md", "ok", 700), new ToolCall("get_file", "README.md", "ok", 200),
                        new ToolCall("get_file_status", "CONTRIBUTING.md", "failed: timeout", 15000)));
        Answer answer = new Answer("Run ./gradlew build", List.of(), 10, 5, "", live);

        view.answer(new AskResult("q", answer, List.of("README.md"), Citations.RESOLVED, 0));

        assertThat(captured.toString()).contains("""
                Live checks: 2 files checked, 1 refreshed, 1 issues found
                  refreshed README.md (b6b7d69 -> 9b55ecf)
                  issue #4322 Timeout on CI https://github.com/o/r/issues/4322
                  some live calls failed, so those parts used the indexed copy (see logs/assistant.log)
                """);
    }
}
