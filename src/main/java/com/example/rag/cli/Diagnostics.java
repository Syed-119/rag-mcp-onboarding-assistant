package com.example.rag.cli;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationQuestion;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class Diagnostics {

    private static final int PREVIEW_CHARS = 140;

    private final RetrievalPipeline pipeline;

    public Diagnostics(RetrievalPipeline pipeline) {
        this.pipeline = pipeline;
    }

    public void dumpEmbedded(List<Document> docs, String source) {
        System.out.println(">>> DUMP embedded text for source=" + source + " (exact bytes sent to the embedder)\n");
        List<Document> chunks = docs.stream().filter(d -> source.equals(d.getMetadata().get(ChunkMetadata.SOURCE))).toList();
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

    public void retrieveProbe(EvaluationQuestion question) {
        System.out.println(">>> RETRIEVE-ONLY PROBE for " + question.id() + ": " + question.question());
        System.out.println("(retrieval only — no chat call, no API key)\n");
        List<Document> top = pipeline.retrieve(question.question());
        for (int k = 0; k < top.size(); k++) {
            Document d = top.get(k);
            String text = d.getText().replace('\n', ' ');
            System.out.println("[" + (k + 1) + "] source=" + d.getMetadata().get(ChunkMetadata.SOURCE));
            System.out.println("    heading=" + d.getMetadata().get(ChunkMetadata.HEADING));
            System.out.println("    preview=" + text.substring(0, Math.min(PREVIEW_CHARS, text.length())) + "...\n");
        }
    }
}
