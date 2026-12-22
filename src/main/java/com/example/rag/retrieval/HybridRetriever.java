package com.example.rag.retrieval;

import com.example.rag.config.RetrievalProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class HybridRetriever {

    private final VectorStore vectors;
    private final KeywordIndex keywords = new KeywordIndex();
    private final RetrievalProperties props;

    public void index(List<Document> docs) {
        vectors.add(docs);
        keywords.add(docs);
    }

    public List<Document> retrieve(String question) {
        return props.mode() == RetrievalProperties.Mode.VECTOR
                ? vector(question, props.topK())
                : hybrid(question, props.topK());
    }

    public List<String> mostDistinctiveWords(String question, int limit) {
        return keywords.mostDistinctiveWords(question, limit);
    }

    public List<Document> vector(String question, int topK) {
        return vectors.similaritySearch(SearchRequest.builder().query(question).topK(topK).build());
    }

    public List<Document> hybrid(String question, int topK) {
        List<Document> semantic = vector(question, props.candidates());
        List<Document> lexical = keywords.search(question, props.candidates());
        return ReciprocalRankFusion.fuse(List.of(semantic, lexical), props.rrfK(), topK);
    }
}
