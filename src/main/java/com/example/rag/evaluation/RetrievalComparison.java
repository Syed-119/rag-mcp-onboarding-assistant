package com.example.rag.evaluation;

import com.example.rag.retrieval.HybridRetriever;
import org.springframework.ai.document.Document;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

public final class RetrievalComparison {

    static final List<List<String>> ANSWER_EVIDENCE = List.of(
            List.of("./gradlew build"),
            List.of("./gradlew build"),
            List.of("open a pull request"),
            List.of("marker interface", "@ExtendWith"),
            List.of("BeforeAllCallback"),
            List.of("@ExtendWith"));

    private RetrievalComparison() {}

    private record Setup(String name, BiFunction<HybridRetriever, String, List<Document>> retrieve) {}

    private static final List<Setup> SETUPS = List.of(
            new Setup("Vector top-5 (001 pilot)", (r, q) -> r.vector(q, 5)),
            new Setup("Vector top-8", (r, q) -> r.vector(q, 8)),
            new Setup("Hybrid top-8", (r, q) -> r.hybrid(q, 8)));

    public static String report(HybridRetriever retriever, String[] questions) {
        int[][] ranks = new int[SETUPS.size()][questions.length];
        for (int s = 0; s < SETUPS.size(); s++) {
            for (int q = 0; q < questions.length; q++) {
                List<Document> results = SETUPS.get(s).retrieve().apply(retriever, questions[q]);
                ranks[s][q] = firstRelevantRank(results, ANSWER_EVIDENCE.get(q));
            }
        }
        StringBuilder md = new StringBuilder("# Retrieval comparison\n\n");
        md.append("Rank of the first retrieved chunk that contains the answer text. `miss` means none was retrieved.\n\n");
        md.append("| # | Question |");
        SETUPS.forEach(s -> md.append(' ').append(s.name()).append(" |"));
        md.append("\n|---|---|").append("---|".repeat(SETUPS.size())).append('\n');
        for (int q = 0; q < questions.length; q++) {
            md.append("| ").append(q + 1).append(" | ").append(questions[q]).append(" |");
            for (int s = 0; s < SETUPS.size(); s++) {
                md.append(' ').append(ranks[s][q] == 0 ? "miss" : String.valueOf(ranks[s][q])).append(" |");
            }
            md.append('\n');
        }
        md.append("| | **Hit rate** |");
        for (int[] setup : ranks) {
            long hits = Arrays.stream(setup).filter(r -> r > 0).count();
            md.append(' ').append(hits).append('/').append(questions.length).append(" |");
        }
        md.append("\n| | **Mean reciprocal rank** |");
        for (int[] setup : ranks) {
            double mrr = Arrays.stream(setup).mapToDouble(r -> r == 0 ? 0 : 1.0 / r).average().orElse(0);
            md.append(' ').append(String.format(Locale.UK, "%.2f", mrr)).append(" |");
        }
        return md.append('\n').toString();
    }

    static int firstRelevantRank(List<Document> results, List<String> evidence) {
        for (int i = 0; i < results.size(); i++) {
            String text = results.get(i).getText();
            if (evidence.stream().anyMatch(text::contains)) {
                return i + 1;
            }
        }
        return 0;
    }
}
