package com.example.rag.retrieval;

import com.example.rag.config.RetrievalProperties;
import com.example.rag.config.RetrievalProperties.Mode;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HybridRetrieverTest {

    private final Document gradle = Document.builder().id("gradle").text("run ./gradlew build to build and test").build();
    private final Document suite = Document.builder().id("suite").text("suite engine selects test classes").build();
    private final VectorStore vectors = mock(VectorStore.class);

    private HybridRetriever retriever(Mode mode) {
        HybridRetriever retriever = new HybridRetriever(vectors, new RetrievalProperties(mode, 2, 20, 60));
        retriever.index(List.of(gradle, suite));
        return retriever;
    }

    @Test
    void indexesDocumentsInTheVectorStore() {
        retriever(Mode.VECTOR);

        verify(vectors).add(List.of(gradle, suite));
    }

    @Test
    void vectorModeReturnsTheVectorResults() {
        when(vectors.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(suite, gradle));

        assertThat(retriever(Mode.VECTOR).retrieve("gradlew")).extracting(Document::getId).containsExactly("suite", "gradle");
    }

    @Test
    void hybridModeLiftsAStrongKeywordMatch() {
        when(vectors.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(suite, gradle));

        assertThat(retriever(Mode.HYBRID).retrieve("gradlew")).extracting(Document::getId).containsExactly("gradle", "suite");
    }
}
