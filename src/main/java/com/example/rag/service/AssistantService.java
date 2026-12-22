package com.example.rag.service;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.model.Answer;
import com.example.rag.model.AskResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AssistantService {

    private final RetrievalPipeline pipeline;
    private final CorpusProperties corpus;
    private final PricingProperties pricing;

    public AskResult ask(String question) throws IOException {
        Answer answer = pipeline.ask(question);
        List<String> citations = Citations.extract(answer.body());
        String status = Citations.status(citations, Citations.corpusFiles(corpus.path()), Citations.issueUrls(answer));
        return new AskResult(question, answer, citations, status, pricing.costUsd(answer.inputTokens(), answer.outputTokens()));
    }
}
