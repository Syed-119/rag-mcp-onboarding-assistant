package com.example.rag.live;

import com.example.rag.config.LiveProperties;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.LiveContext;
import com.example.rag.model.LiveFile;
import com.example.rag.model.LiveFileStatus;
import com.example.rag.model.LiveIssue;
import com.example.rag.model.RefreshedFile;
import com.example.rag.model.ToolCall;
import com.example.rag.model.ToolResult;
import com.example.rag.retrieval.Chunker;
import com.example.rag.retrieval.HybridRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class LiveContextBuilder {

    private static final int MAX_SEARCH_WORDS = 3;
    private static final String SEARCH_OR = " OR ";

    private final DocsMcpClient client;
    private final HybridRetriever retriever;
    private final EmbeddingModel embeddings;
    private final LiveProperties live;

    public LiveContext build(String question, List<Document> retrieved) {
        if (!live.enabled()) {
            return LiveContext.indexedOnly(retrieved);
        }
        List<ToolCall> calls = new ArrayList<>();
        List<RefreshedFile> refreshed = new ArrayList<>();
        Map<String, List<Document>> liveChunks = new HashMap<>();

        for (String source : sources(retrieved)) {
            String indexedVersion = versionOf(source, retrieved);
            ToolResult<LiveFileStatus> status = client.fileStatus(source);
            calls.add(status.call());
            if (status.value().isEmpty() || status.value().get().version().equals(indexedVersion)) {
                continue;
            }
            ToolResult<LiveFile> file = client.file(source);
            calls.add(file.call());
            file.value().ifPresent(f -> {
                liveChunks.put(source, Chunker.chunk(f.text(), source, f.version()));
                refreshed.add(new RefreshedFile(source, indexedVersion, f.version()));
            });
        }

        List<LiveIssue> issues = List.of();
        String query = issueQuery(question);
        if (live.maxIssues() > 0 && !query.isBlank()) {
            ToolResult<List<LiveIssue>> found = client.searchIssues(query, live.maxIssues());
            calls.add(found.call());
            issues = found.value().orElse(List.of());
        }
        return new LiveContext(swapStale(question, retrieved, liveChunks), issues, refreshed, calls);
    }

    String issueQuery(String question) {
        return String.join(SEARCH_OR, retriever.mostDistinctiveWords(question, MAX_SEARCH_WORDS));
    }

    private List<Document> swapStale(String question, List<Document> retrieved, Map<String, List<Document>> liveChunks) {
        if (liveChunks.isEmpty()) {
            return retrieved;
        }
        float[] questionVector = embeddings.embed(question);
        Map<String, Iterator<Document>> bestFirst = new HashMap<>();
        liveChunks.forEach((source, chunks) -> {
            Map<Document, Double> similarity = new HashMap<>();
            chunks.forEach(d -> similarity.put(d, cosine(questionVector, embeddings.embed(d.getText()))));
            bestFirst.put(source, chunks.stream()
                    .sorted(Comparator.comparingDouble(similarity::get).reversed())
                    .iterator());
        });

        List<Document> result = new ArrayList<>();
        for (Document chunk : retrieved) {
            Iterator<Document> replacements = bestFirst.get(source(chunk));
            if (replacements == null) {
                result.add(chunk);
            } else if (replacements.hasNext()) {
                result.add(replacements.next());
            }
        }
        return result;
    }

    private static Set<String> sources(List<Document> chunks) {
        return chunks.stream().map(LiveContextBuilder::source).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String versionOf(String source, List<Document> chunks) {
        return chunks.stream().filter(d -> source.equals(source(d)))
                .map(d -> (String) d.getMetadata().get(ChunkMetadata.VERSION))
                .findFirst().orElse("");
    }

    private static String source(Document chunk) {
        return (String) chunk.getMetadata().get(ChunkMetadata.SOURCE);
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return normA == 0 || normB == 0 ? 0 : dot / Math.sqrt(normA * normB);
    }
}
