package com.example.rag.evaluation;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CitationsTest {

    private final Set<String> corpus = Set.of("README.md", "documentation/modules/ROOT/pages/extensions/overview.adoc");

    @Test
    void extractsEachCitedFileOnceInOrder() {
        String answer = "Run it (source: README.md :: Build) and see overview.adoc, then README.md again.";

        assertThat(Citations.extract(answer)).containsExactly("README.md", "overview.adoc");
    }

    @Test
    void resolvesCitationsByFullPathOrFileName() {
        assertThat(Citations.status(List.of("README.md", "overview.adoc"), corpus)).isEqualTo(Citations.RESOLVED);
    }

    @Test
    void reportsCitationsThatAreNotInTheCorpus() {
        assertThat(Citations.status(List.of("README.md", "made-up.md"), corpus)).isEqualTo("NO — unresolved: made-up.md");
    }

    @Test
    void reportsAnswersWithoutCitations() {
        assertThat(Citations.status(List.of(), corpus)).isEqualTo(Citations.NONE_FOUND);
    }
}
