package com.example.rag.evaluation;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.EvaluationProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.exception.UnknownQuestionException;
import com.example.rag.model.Answer;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationQuestion;
import com.example.rag.retrieval.HybridRetriever;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class EvaluationRunner {

    private static final Path README = Path.of("README.md");
    private static final String ANSWERS_FILE = "answers.md";
    private static final String RESULTS_FILE = "results.md";
    private static final String COMPARISON_FILE = "retrieval-comparison.md";

    private final RetrievalPipeline pipeline;
    private final HybridRetriever retriever;
    private final QuestionSet questionSet;
    private final Path corpus;
    private final Path outputDir;
    private final PricingProperties pricing;
    private final int maxTokens;

    public EvaluationRunner(RetrievalPipeline pipeline, HybridRetriever retriever, QuestionSet questionSet,
                            CorpusProperties corpus, EvaluationProperties evaluation, PricingProperties pricing,
                            @Value("${spring.ai.anthropic.chat.options.max-tokens}") int maxTokens) {
        this.pipeline = pipeline;
        this.retriever = retriever;
        this.questionSet = questionSet;
        this.corpus = corpus.path();
        this.outputDir = evaluation.outputDir();
        this.pricing = pricing;
        this.maxTokens = maxTokens;
    }

    public void runAll() throws IOException {
        Run run = ask(questionSet.all(), false);
        Files.createDirectories(outputDir);
        Files.writeString(outputDir.resolve(ANSWERS_FILE), EvaluationReport.answersFile(run.blocks(), run.summary()));
        Files.writeString(outputDir.resolve(RESULTS_FILE), EvaluationReport.resultsFile(run.rows(), run.flags()));
        if (Files.exists(README)) {
            Files.writeString(README, EvaluationReport.withTotals(Files.readString(README), run.summary()));
        }
    }

    public void runOne(String id) throws IOException {
        EvaluationQuestion question = questionSet.byId(id).orElseThrow(() -> new UnknownQuestionException(id));
        System.out.println(">>> SINGLE-QUESTION PROBE: running only " + question.id() + " (evidence/ and README not written)\n");
        ask(List.of(question), true);
        System.out.println("(probe run — evidence/ and README not written)");
    }

    public void compareRetrieval() throws IOException {
        String report = RetrievalComparison.report(retriever, questionSet.all());
        System.out.println(report);
        Files.createDirectories(outputDir);
        Files.writeString(outputDir.resolve(COMPARISON_FILE), report);
    }

    private record Run(List<String> blocks, List<EvaluationReport.Row> rows, List<String> flags, String summary) {}

    private Run ask(List<EvaluationQuestion> questions, boolean showRawResponse) throws IOException {
        Set<String> corpusFiles = Citations.corpusFiles(corpus);
        List<String> blocks = new ArrayList<>();
        List<EvaluationReport.Row> rows = new ArrayList<>();
        List<String> flags = new ArrayList<>();
        long totalIn = 0;
        long totalOut = 0;

        for (EvaluationQuestion q : questions) {
            Answer answer = pipeline.ask(q.question());
            if (showRawResponse) {
                printRawResponse(answer);
            }
            long in = answer.inputTokens();
            long out = answer.outputTokens();
            totalIn += in;
            totalOut += out;

            List<String> cited = Citations.extract(answer.body());
            String status = Citations.status(cited, corpusFiles);
            String block = EvaluationReport.block(q.id(), q.question(), answer.body(), cited, status, answer.chunks().size(), in, out);
            System.out.println(block);
            blocks.add(block);
            rows.add(new EvaluationReport.Row(q.question(), status));
            flags.addAll(flags(q.id(), cited, out, answer));
        }

        String summary = EvaluationReport.summary(totalIn, totalOut, pricing);
        System.out.println(EvaluationReport.SEPARATOR + "\n" + summary);
        return new Run(blocks, rows, flags, summary);
    }

    private static void printRawResponse(Answer answer) {
        System.out.println(">>>RAW START<<<");
        System.out.println(answer.body());
        System.out.println(">>>RAW END<<<");
        System.out.println("raw length = " + answer.body().length());
        System.out.println(answer.responseBlocks());
    }

    private List<String> flags(String id, List<String> cited, long outputTokens, Answer answer) {
        List<String> flags = new ArrayList<>();
        List<String> chunkFiles = answer.chunks().stream()
                .map(d -> (String) d.getMetadata().get(ChunkMetadata.SOURCE)).distinct().toList();
        if (cited.isEmpty()) {
            flags.add(id + ": no citations found in the answer (citation check fails).");
        }
        if (outputTokens == maxTokens) {
            flags.add(id + ": completion tokens equal max-tokens (" + maxTokens + ") — answer may be truncated.");
        }
        if (chunkFiles.size() == 1) {
            flags.add(id + ": all retrieved chunks came from a single file (" + chunkFiles.getFirst() + ").");
        }
        return flags;
    }
}
