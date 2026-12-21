package com.example.rag.cli;

import com.example.rag.exception.MissingApiKeyException;
import com.example.rag.service.AssistantService;
import com.example.rag.service.DiagnosticsService;
import com.example.rag.service.EvaluationService;
import com.example.rag.service.IndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class AssistantRunner implements ApplicationRunner {

    private final IndexService index;
    private final AssistantService assistant;
    private final EvaluationService evaluation;
    private final DiagnosticsService diagnostics;
    private final ConsoleView view;

    @Value("${spring.ai.anthropic.api-key:}")
    private final String apiKey;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        RunMode mode = RunMode.from(args);
        if (mode.needsChatModel() && apiKey.isBlank()) {
            throw new MissingApiKeyException();
        }
        view.indexed(index.indexCorpus());

        switch (mode) {
            case EVALUATE -> view.evaluation(evaluation.evaluateAndRecord());
            case ASK -> view.answer(assistant.ask(mode.value(args)));
            case QUESTION -> view.probe(evaluation.evaluateOne(mode.value(args)));
            case RETRIEVE_ONLY -> view.retrieved(diagnostics.retrieve(mode.value(args)));
            case DUMP_SOURCE -> view.embedded(mode.value(args), diagnostics.chunksFrom(mode.value(args)));
            case COMPARE_RETRIEVAL -> view.comparison(evaluation.compareRetrieval());
        }
    }
}
