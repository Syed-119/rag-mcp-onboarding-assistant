package com.example.rag.cli;

import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.model.Answer;
import com.example.rag.model.LiveContext;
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
}
