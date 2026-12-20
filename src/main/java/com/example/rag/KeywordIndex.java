package com.example.rag;

import org.springframework.ai.document.Document;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class KeywordIndex {

    private static final double K1 = 1.2;
    private static final double B = 0.75;
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does", "for", "from", "how", "i",
            "if", "in", "is", "it", "my", "of", "on", "or", "so", "that", "the", "this", "to", "use", "what",
            "when", "which", "with", "you", "your");

    private final List<Document> docs = new ArrayList<>();
    private final List<Map<String, Integer>> termCounts = new ArrayList<>();
    private final List<Integer> lengths = new ArrayList<>();
    private final Map<String, Integer> docFrequency = new HashMap<>();
    private double averageLength;

    void add(List<Document> documents) {
        for (Document doc : documents) {
            List<String> terms = tokenize(doc.getText());
            Map<String, Integer> counts = new HashMap<>();
            terms.forEach(t -> counts.merge(t, 1, Integer::sum));
            counts.keySet().forEach(t -> docFrequency.merge(t, 1, Integer::sum));
            docs.add(doc);
            termCounts.add(counts);
            lengths.add(terms.size());
        }
        averageLength = lengths.stream().mapToInt(Integer::intValue).average().orElse(0);
    }

    List<Document> search(String query, int limit) {
        List<String> queryTerms = tokenize(query).stream().distinct().toList();
        List<Scored> scored = new ArrayList<>();
        for (int i = 0; i < docs.size(); i++) {
            double score = score(queryTerms, termCounts.get(i), lengths.get(i));
            if (score > 0) {
                scored.add(new Scored(docs.get(i), score));
            }
        }
        return scored.stream()
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(limit)
                .map(Scored::doc)
                .toList();
    }

    private double score(List<String> queryTerms, Map<String, Integer> counts, int length) {
        double score = 0;
        for (String term : queryTerms) {
            int tf = counts.getOrDefault(term, 0);
            if (tf == 0) {
                continue;
            }
            int df = docFrequency.get(term);
            double idf = Math.log(1 + (docs.size() - df + 0.5) / (df + 0.5));
            score += idf * tf * (K1 + 1) / (tf + K1 * (1 - B + B * length / averageLength));
        }
        return score;
    }

    static List<String> tokenize(String text) {
        return Arrays.stream(text.toLowerCase().split("[^a-z0-9]+"))
                .filter(t -> t.length() > 1 && !STOP_WORDS.contains(t))
                .toList();
    }

    private record Scored(Document doc, double score) {}
}
