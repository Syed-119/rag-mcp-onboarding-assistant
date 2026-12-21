package com.example.rag.evaluation;

import com.example.rag.config.EvaluationProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.model.EvaluationResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;

@Component
@RequiredArgsConstructor
public class EvidenceWriter {

    private static final String ANSWERS_FILE = "answers.md";
    private static final String RESULTS_FILE = "results.md";
    private static final String COMPARISON_FILE = "retrieval-comparison.md";

    private final EvaluationProperties evaluation;

    public void writeEvaluation(EvaluationResult result, PricingProperties pricing) throws IOException {
        String summary = EvaluationReport.summary(result, pricing);
        Files.createDirectories(evaluation.outputDir());
        Files.writeString(evaluation.outputDir().resolve(ANSWERS_FILE), EvaluationReport.answersFile(result, summary));
        Files.writeString(evaluation.outputDir().resolve(RESULTS_FILE), EvaluationReport.resultsFile(result));
        if (Files.exists(evaluation.readme())) {
            Files.writeString(evaluation.readme(), EvaluationReport.withTotals(Files.readString(evaluation.readme()), summary));
        }
    }

    public void writeComparison(String report) throws IOException {
        Files.createDirectories(evaluation.outputDir());
        Files.writeString(evaluation.outputDir().resolve(COMPARISON_FILE), report);
    }
}
