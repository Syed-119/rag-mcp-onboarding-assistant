package com.example.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class KeywordIndexTest {

    private static Document doc(String id, String text) {
        return Document.builder().id(id).text(text).build();
    }

    @Test
    void ranksTheDocumentWithTheRarestMatchingTermFirst() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(
                doc("common", "test test test runner"),
                doc("rare", "register an extension with ExtendWith"),
                doc("other", "test lifecycle")));

        assertThat(index.search("how do I register a test extension", 3))
                .extracting(Document::getId)
                .startsWith("rare");
    }

    @Test
    void returnsNothingWhenNoTermMatches() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("a", "gradle build")));

        assertThat(index.search("kotlin coroutines", 5)).isEmpty();
    }

    @Test
    void respectsTheLimit() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("a", "build"), doc("b", "build"), doc("c", "build")));

        assertThat(index.search("build", 2)).hasSize(2);
    }

    @Test
    void tokenizesCaseInsensitivelyAndDropsStopWordsAndPunctuation() {
        assertThat(KeywordIndex.tokenize("How do I run ./gradlew Build?"))
                .containsExactly("run", "gradlew", "build");
    }
}
