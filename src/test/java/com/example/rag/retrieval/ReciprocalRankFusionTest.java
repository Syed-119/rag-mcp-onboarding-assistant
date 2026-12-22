package com.example.rag.retrieval;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReciprocalRankFusionTest {

    private static Document doc(String id) {
        return Document.builder().id(id).text(id).build();
    }

    @Test
    void documentsRankedByBothListsComeFirst() {
        List<Document> vector = List.of(doc("a"), doc("shared"), doc("b"));
        List<Document> keyword = List.of(doc("c"), doc("shared"), doc("d"));

        assertThat(ReciprocalRankFusion.fuse(List.of(vector, keyword), 60, 5))
                .extracting(Document::getId)
                .startsWith("shared");
    }

    @Test
    void keepsEachDocumentOnceAndAppliesTheLimit() {
        List<Document> vector = List.of(doc("a"), doc("b"), doc("c"));
        List<Document> keyword = List.of(doc("b"), doc("a"), doc("d"));

        assertThat(ReciprocalRankFusion.fuse(List.of(vector, keyword), 60, 3))
                .extracting(Document::getId)
                .hasSize(3)
                .doesNotHaveDuplicates();
    }

    @Test
    void keepsTheOrderOfASingleRanking() {
        List<Document> only = List.of(doc("x"), doc("y"), doc("z"));

        assertThat(ReciprocalRankFusion.fuse(List.of(only), 60, 3))
                .extracting(Document::getId)
                .containsExactly("x", "y", "z");
    }
}
