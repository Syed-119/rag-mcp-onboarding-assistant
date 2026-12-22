package com.example.rag.service;

import com.example.rag.config.CorpusProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.model.IndexStats;
import com.example.rag.retrieval.Chunker;
import com.example.rag.retrieval.HybridRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class IndexService {

    private final HybridRetriever retriever;
    private final CorpusProperties corpus;
    private List<Document> chunks = List.of();

    public IndexStats indexCorpus() throws IOException {
        chunks = Chunker.load(corpus.path());
        retriever.index(chunks);
        return new IndexStats(chunks.size(), Citations.corpusFiles(corpus.path()).size());
    }

    public List<Document> indexedChunks() {
        return chunks;
    }
}
