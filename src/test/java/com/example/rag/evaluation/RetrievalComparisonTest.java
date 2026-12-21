package com.example.rag.evaluation;

import com.example.rag.cli.EvidenceRunner;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RetrievalComparisonTest {

    private final List<Document> results = List.of(
            Document.builder().text("sponsors and latest releases").build(),
            Document.builder().text("All modules can be built and tested with ./gradlew build").build());

    @Test
    void returnsTheOneBasedRankOfTheFirstChunkWithTheAnswer() {
        assertThat(RetrievalComparison.firstRelevantRank(results, List.of("./gradlew build"))).isEqualTo(2);
    }

    @Test
    void returnsZeroWhenNoChunkContainsTheAnswer() {
        assertThat(RetrievalComparison.firstRelevantRank(results, List.of("@ExtendWith"))).isZero();
    }

    @Test
    void hasAnswerEvidenceForEveryPilotQuestion() {
        assertThat(RetrievalComparison.ANSWER_EVIDENCE).hasSize(EvidenceRunner.QUESTIONS.length);
    }
}
