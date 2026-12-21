package com.example.rag.cli;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

@Component
public class AskCommand {

    private final RetrievalPipeline pipeline;
    private final Path corpus;
    private final PricingProperties pricing;

    public AskCommand(RetrievalPipeline pipeline, CorpusProperties corpus, PricingProperties pricing) {
        this.pipeline = pipeline;
        this.corpus = corpus.path();
        this.pricing = pricing;
    }

    public void ask(String question) throws IOException {
        RetrievalPipeline.Answer answer = pipeline.ask(question, false);
        List<String> cited = Citations.extract(answer.body());
        String status = Citations.status(cited, Citations.corpusFiles(corpus));
        long in = ((Number) answer.usage().getPromptTokens()).longValue();
        long out = ((Number) answer.usage().getCompletionTokens()).longValue();
        System.out.println(format(question, answer.body(), cited, status, in, out, pricing));
    }

    static String format(String question, String answer, List<String> cited, String citationStatus,
                         long inputTokens, long outputTokens, PricingProperties pricing) {
        return "Question: " + question + "\n\n"
                + answer.strip() + "\n\n"
                + "Sources: " + (cited.isEmpty() ? "(none)" : String.join(", ", cited)) + "\n"
                + "Citation check: " + citationStatus + "\n"
                + String.format(Locale.US, "Tokens: %d in, %d out, cost $%.4f", inputTokens, outputTokens,
                        pricing.costUsd(inputTokens, outputTokens));
    }
}
