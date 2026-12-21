package com.example.rag.cli;

import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.EvaluationReport;
import com.example.rag.model.AskResult;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationResult;
import com.example.rag.model.IndexStats;
import com.example.rag.model.QuestionResult;
import com.example.rag.model.RetrievalProbe;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class ConsoleView {

    private static final int PREVIEW_CHARS = 140;

    private final PricingProperties pricing;

    public void indexed(IndexStats stats) {
        System.out.println("Indexed " + stats.chunks() + " chunks from " + stats.corpusFiles() + " corpus files.\n");
    }

    public void answer(AskResult result) {
        System.out.println("Question: " + result.question() + "\n");
        System.out.println(result.answer().body().strip() + "\n");
        System.out.println("Sources: " + (result.citations().isEmpty() ? "(none)" : String.join(", ", result.citations())));
        System.out.println("Citation check: " + result.citationStatus());
        System.out.println(String.format(Locale.US, "Tokens: %d in, %d out, cost $%.4f",
                result.answer().inputTokens(), result.answer().outputTokens(), result.costUsd()));
    }

    public void evaluation(EvaluationResult result) {
        result.questions().forEach(q -> System.out.println(EvaluationReport.block(q)));
        System.out.println(EvaluationReport.SEPARATOR + "\n" + EvaluationReport.summary(result, pricing));
    }

    public void probe(EvaluationResult result) {
        QuestionResult only = result.questions().getFirst();
        System.out.println(">>> SINGLE-QUESTION PROBE: running only " + only.question().id() + " (evidence/ and README not written)\n");
        System.out.println(">>>RAW START<<<");
        System.out.println(only.answer().body());
        System.out.println(">>>RAW END<<<");
        System.out.println("raw length = " + only.answer().body().length());
        System.out.println(only.answer().responseBlocks());
        evaluation(result);
        System.out.println("(probe run — evidence/ and README not written)");
    }

    public void retrieved(RetrievalProbe probe) {
        System.out.println(">>> RETRIEVE-ONLY PROBE for " + probe.question().id() + ": " + probe.question().question());
        System.out.println("(retrieval only — no chat call, no API key)\n");
        List<Document> chunks = probe.chunks();
        for (int k = 0; k < chunks.size(); k++) {
            Document d = chunks.get(k);
            String text = d.getText().replace('\n', ' ');
            System.out.println("[" + (k + 1) + "] source=" + d.getMetadata().get(ChunkMetadata.SOURCE));
            System.out.println("    heading=" + d.getMetadata().get(ChunkMetadata.HEADING));
            System.out.println("    preview=" + text.substring(0, Math.min(PREVIEW_CHARS, text.length())) + "...\n");
        }
    }

    public void embedded(String source, List<Document> chunks) {
        System.out.println(">>> DUMP embedded text for source=" + source + " (exact bytes sent to the embedder)\n");
        for (int k = 0; k < chunks.size(); k++) {
            Document d = chunks.get(k);
            System.out.println("----- chunk " + (k + 1) + "  (heading metadata = " + d.getMetadata().get(ChunkMetadata.HEADING) + ") -----");
            System.out.println(">>>EMBED START<<<");
            System.out.println(d.getText());
            System.out.println(">>>EMBED END<<<");
            System.out.println("embedded length = " + d.getText().length() + "\n");
        }
        if (chunks.isEmpty()) {
            System.out.println("(no chunks indexed from that source)");
        }
    }

    public void comparison(String report) {
        System.out.println(report);
    }
}
