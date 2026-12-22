package com.example.rag.service;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.evaluation.EvidenceWriter;
import com.example.rag.evaluation.QuestionSet;
import com.example.rag.evaluation.RetrievalComparison;
import com.example.rag.exception.UnknownQuestionException;
import com.example.rag.model.Answer;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationQuestion;
import com.example.rag.model.EvaluationResult;
import com.example.rag.model.QuestionResult;
import com.example.rag.retrieval.HybridRetriever;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class EvaluationService {

    private final RetrievalPipeline pipeline;
    private final HybridRetriever retriever;
    private final QuestionSet questionSet;
    private final EvidenceWriter evidence;
    private final CorpusProperties corpus;
    private final PricingProperties pricing;

    @Value("${spring.ai.anthropic.chat.options.max-tokens}")
    private final int maxTokens;

    public EvaluationResult evaluateAndRecord() throws IOException {
        EvaluationResult result = evaluate(questionSet.all());
        evidence.writeEvaluation(result, pricing);
        return result;
    }

    public EvaluationResult evaluateOne(String id) throws IOException {
        EvaluationQuestion question = questionSet.byId(id).orElseThrow(() -> new UnknownQuestionException(id));
        return evaluate(List.of(question));
    }

    public String compareRetrieval() throws IOException {
        String report = RetrievalComparison.report(retriever, questionSet.all());
        evidence.writeComparison(report);
        return report;
    }

    EvaluationResult evaluate(List<EvaluationQuestion> questions) throws IOException {
        Set<String> corpusFiles = Citations.corpusFiles(corpus.path());
        List<QuestionResult> results = new ArrayList<>();
        long totalIn = 0;
        long totalOut = 0;
        for (EvaluationQuestion question : questions) {
            Answer answer = pipeline.ask(question.question());
            List<String> citations = Citations.extract(answer.body());
            String status = Citations.status(citations, corpusFiles, Citations.issueUrls(answer));
            results.add(new QuestionResult(question, answer, citations, status, flags(question.id(), citations, answer)));
            totalIn += answer.inputTokens();
            totalOut += answer.outputTokens();
        }
        return new EvaluationResult(results, totalIn, totalOut, pricing.costUsd(totalIn, totalOut));
    }

    private List<String> flags(String id, List<String> citations, Answer answer) {
        List<String> flags = new ArrayList<>();
        List<String> chunkFiles = answer.chunks().stream()
                .map(d -> (String) d.getMetadata().get(ChunkMetadata.SOURCE)).distinct().toList();
        if (citations.isEmpty()) {
            flags.add(id + ": no citations found in the answer (citation check fails).");
        }
        if (answer.outputTokens() == maxTokens) {
            flags.add(id + ": completion tokens equal max-tokens (" + maxTokens + ") — answer may be truncated.");
        }
        if (chunkFiles.size() == 1) {
            flags.add(id + ": all retrieved chunks came from a single file (" + chunkFiles.getFirst() + ").");
        }
        return flags;
    }
}
