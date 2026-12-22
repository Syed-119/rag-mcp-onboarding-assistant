package com.example.rag.cli;

import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.EvaluationReport;
import com.example.rag.live.RepoDocsClient;
import com.example.rag.model.AskResult;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationResult;
import com.example.rag.model.EvidenceEntry;
import com.example.rag.model.IndexStats;
import com.example.rag.model.LiveContext;
import com.example.rag.model.QuestionResult;
import com.example.rag.model.RetrievalProbe;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class ConsoleView {

    private static final int PREVIEW_CHARS = 140;
    private static final int SHORT_VERSION = 7;

    private final MessageSource messages;
    private final PricingProperties pricing;

    public void indexed(IndexStats stats) {
        say("console.indexed", stats.chunks(), stats.corpusFiles());
    }

    public void answer(AskResult result) {
        say("console.ask.question", result.question());
        say("console.ask.answer", result.answer().body().strip());
        String sources = result.citations().isEmpty() ? text("console.ask.no-sources") : String.join(", ", result.citations());
        say("console.ask.sources", sources);
        say("console.ask.citation-check", result.citationStatus());
        say("console.ask.tokens", result.answer().inputTokens(), result.answer().outputTokens(),
                String.format(Locale.US, "%.4f", result.costUsd()));
        live(result.answer().live());
    }

    private void live(LiveContext live) {
        if (!live.checked()) {
            say("console.live.off");
            return;
        }
        say("console.live.summary", live.callsTo(RepoDocsClient.FILE_STATUS), live.refreshed().size(), live.issues().size());
        live.refreshed().forEach(f -> say("console.live.refreshed", f.path(), shortVersion(f.indexedVersion()), shortVersion(f.liveVersion())));
        live.issues().forEach(i -> say("console.live.issue", i.number(), i.title(), i.url()));
        if (live.degraded()) {
            say("console.live.degraded");
        }
    }

    private static String shortVersion(String version) {
        return version.length() > SHORT_VERSION ? version.substring(0, SHORT_VERSION) : version;
    }

    public void evaluation(EvaluationResult result) {
        result.questions().forEach(q -> System.out.println(EvaluationReport.render(EvidenceEntry.of(q))));
        System.out.println(EvaluationReport.SEPARATOR + "\n" + EvaluationReport.summary(result, pricing));
    }

    public void probe(EvaluationResult result) {
        QuestionResult only = result.questions().getFirst();
        say("console.probe.header", only.question().id());
        say("console.probe.raw-start");
        System.out.println(only.answer().body());
        say("console.probe.raw-end");
        say("console.probe.raw-length", only.answer().body().length());
        System.out.println(only.answer().responseBlocks());
        evaluation(result);
        say("console.probe.footer");
    }

    public void retrieved(RetrievalProbe probe) {
        say("console.retrieve.header", probe.question().id(), probe.question().question());
        say("console.retrieve.note");
        List<Document> chunks = probe.chunks();
        for (int k = 0; k < chunks.size(); k++) {
            Document d = chunks.get(k);
            String text = d.getText().replace('\n', ' ');
            say("console.retrieve.source", k + 1, d.getMetadata().get(ChunkMetadata.SOURCE));
            say("console.retrieve.heading", d.getMetadata().get(ChunkMetadata.HEADING));
            say("console.retrieve.preview", text.substring(0, Math.min(PREVIEW_CHARS, text.length())));
        }
    }

    public void embedded(String source, List<Document> chunks) {
        say("console.dump.header", source);
        for (int k = 0; k < chunks.size(); k++) {
            Document d = chunks.get(k);
            say("console.dump.chunk", k + 1, d.getMetadata().get(ChunkMetadata.HEADING));
            say("console.dump.start");
            System.out.println(d.getText());
            say("console.dump.end");
            say("console.dump.length", d.getText().length());
        }
        if (chunks.isEmpty()) {
            say("console.dump.none");
        }
    }

    public void comparison(String report) {
        System.out.println(report);
    }

    private void say(String code, Object... args) {
        System.out.println(text(code, args));
    }

    private String text(String code, Object... args) {
        Object[] plain = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            plain[i] = String.valueOf(args[i]);
        }
        return messages.getMessage(code, plain, Locale.ROOT);
    }
}
