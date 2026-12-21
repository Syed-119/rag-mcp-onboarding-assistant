package com.example.rag.retrieval;

import org.springframework.ai.document.Document;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ReciprocalRankFusion {

    private ReciprocalRankFusion() {}

    static List<Document> fuse(List<List<Document>> rankings, int k, int limit) {
        Map<String, Document> byId = new LinkedHashMap<>();
        Map<String, Double> scores = new LinkedHashMap<>();
        for (List<Document> ranking : rankings) {
            for (int rank = 0; rank < ranking.size(); rank++) {
                Document doc = ranking.get(rank);
                byId.putIfAbsent(doc.getId(), doc);
                scores.merge(doc.getId(), 1.0 / (k + rank + 1), Double::sum);
            }
        }
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder()))
                .limit(limit)
                .map(e -> byId.get(e.getKey()))
                .toList();
    }
}
