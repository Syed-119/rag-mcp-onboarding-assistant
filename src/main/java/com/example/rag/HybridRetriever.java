package com.example.rag;

import com.example.rag.config.RetrievalProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class HybridRetriever {

    private final VectorStore vectors;
    private final KeywordIndex keywords = new KeywordIndex();
    private final RetrievalProperties props;

    HybridRetriever(VectorStore vectors, RetrievalProperties props) {
        this.vectors = vectors;
        this.props = props;
    }

    void index(List<Document> docs) {
        vectors.add(docs);
        keywords.add(docs);
    }

    List<Document> retrieve(String question) {
        return props.mode() == RetrievalProperties.Mode.VECTOR
                ? vector(question, props.topK())
                : hybrid(question, props.topK());
    }

    List<Document> vector(String question, int topK) {
        return vectors.similaritySearch(SearchRequest.builder().query(question).topK(topK).build());
    }

    List<Document> hybrid(String question, int topK) {
        List<Document> semantic = vector(question, props.candidates());
        List<Document> lexical = keywords.search(question, props.candidates());
        return ReciprocalRankFusion.fuse(List.of(semantic, lexical), props.rrfK(), topK);
    }
}
