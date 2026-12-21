package com.example.rag.cli;

import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AskCommandTest {

    @Test
    void showsTheAnswerWithItsSourcesAndCost() {
        String output = AskCommand.format("How do I build JUnit?",
                "Run ./gradlew build (source: README.md :: Building from Source)\n", List.of("README.md"),
                Citations.RESOLVED, 5000, 300, new PricingProperties(0.10, 0.50));

        assertThat(output).isEqualTo("""
                Question: How do I build JUnit?

                Run ./gradlew build (source: README.md :: Building from Source)

                Sources: README.md
                Citation check: yes
                Tokens: 5000 in, 300 out, cost $0.0007""");
    }

    @Test
    void saysSoWhenAnAnswerHasNoSources() {
        String output = AskCommand.format("q", "I don't know based on the provided documentation.", List.of(),
                Citations.NONE_FOUND, 10, 5, new PricingProperties(0.10, 0.50));

        assertThat(output).contains("Sources: (none)").contains("Citation check: NO — no citations found");
    }
}
