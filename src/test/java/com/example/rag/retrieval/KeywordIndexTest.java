package com.example.rag.retrieval;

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
    void matchesDifferentFormsOfTheSameWord() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("built", "All modules can be built and tested with the Gradle Wrapper"), doc("other", "nested classes")));

        assertThat(index.search("how are modules tests run", 2)).extracting(Document::getId).containsExactly("built");
    }

    @Test
    void ignoresQueriesMadeOnlyOfStopWords() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("a", "the build is in the repository")));

        assertThat(index.search("the is in", 5)).isEmpty();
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
    void handlesQueriesWithSearchSyntaxCharacters() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("a", "register with @ExtendWith(MyExtension.class)")));

        assertThat(index.search("@ExtendWith(MyExtension.class) AND OR \"", 5)).extracting(Document::getId).containsExactly("a");
    }

    @Test
    void ranksTheWordsOfAQuestionByHowRareTheyAreInTheDocs() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(
                doc("a", "Build from source with gradle"),
                doc("b", "Run tests from the console and build reports"),
                doc("c", "Configure parameters from a properties file")));

        assertThat(index.mostDistinctiveWords("How do I build the project from source with gradle?", 3))
                .containsExactly("how", "project", "source");
    }

    @Test
    void dropsShortWordsAndStopWords() {
        KeywordIndex index = new KeywordIndex();
        index.add(List.of(doc("a", "gradle build")));

        assertThat(index.mostDistinctiveWords("I do the build", 5)).containsExactly("build");
    }
}
