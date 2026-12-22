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
        assertThat(Citations.status(List.of("README.md", "overview.adoc"), corpus, Set.of())).isEqualTo(Citations.RESOLVED);
    }

    @Test
    void reportsCitationsThatAreNotInTheCorpus() {
        assertThat(Citations.status(List.of("README.md", "made-up.md"), corpus, Set.of())).isEqualTo("NO — unresolved: made-up.md");
    }

    @Test
    void reportsAnswersWithoutCitations() {
        assertThat(Citations.status(List.of(), corpus, Set.of())).isEqualTo(Citations.NONE_FOUND);
    }

    @Test
    void extractsIssueLinks() {
        String answer = "Seen in https://github.com/junit-team/junit-framework/issues/4322 and README.md.";

        assertThat(Citations.extract(answer)).containsExactlyInAnyOrder("README.md", "https://github.com/junit-team/junit-framework/issues/4322");
    }

    @Test
    void resolvesIssueLinksOnlyIfTheyWereInTheContext() {
        String retrieved = "https://github.com/junit-team/junit-framework/issues/4322";

        assertThat(Citations.status(List.of(retrieved), corpus, Set.of(retrieved))).isEqualTo(Citations.RESOLVED);
        assertThat(Citations.status(List.of("https://github.com/junit-team/junit-framework/issues/1"), corpus, Set.of(retrieved)))
                .startsWith("NO — unresolved");
    }
}
