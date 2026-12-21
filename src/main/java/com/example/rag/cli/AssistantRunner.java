package com.example.rag.cli;

import com.example.rag.config.CorpusProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.evaluation.EvaluationRunner;
import com.example.rag.evaluation.QuestionSet;
import com.example.rag.exception.UnknownQuestionException;
import com.example.rag.model.EvaluationQuestion;
import com.example.rag.retrieval.Chunker;
import com.example.rag.retrieval.HybridRetriever;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@Component
public class AssistantRunner implements ApplicationRunner {

    private static final String MISSING_KEY = """
            ANTHROPIC_API_KEY is not set.
            This mode needs an Anthropic API key for the chat model (embeddings are local and free).
            Export your key and re-run, e.g.:
                export ANTHROPIC_API_KEY=sk-ant-...
                mvn spring-boot:run""";

    private final HybridRetriever retriever;
    private final EvaluationRunner evaluation;
    private final Diagnostics diagnostics;
    private final AskCommand askCommand;
    private final QuestionSet questionSet;
    private final Path corpus;
    private final String apiKey;

    public AssistantRunner(HybridRetriever retriever, EvaluationRunner evaluation, Diagnostics diagnostics, AskCommand askCommand,
                           QuestionSet questionSet, CorpusProperties corpus,
                           @Value("${spring.ai.anthropic.api-key:}") String apiKey) {
        this.retriever = retriever;
        this.evaluation = evaluation;
        this.diagnostics = diagnostics;
        this.askCommand = askCommand;
        this.questionSet = questionSet;
        this.corpus = corpus.path();
        this.apiKey = apiKey;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        RunMode mode = RunMode.from(args);
        if (mode.needsChatModel() && apiKey.isBlank()) {
            throw new IllegalStateException(MISSING_KEY);
        }
        List<Document> docs = Chunker.load(corpus);
        retriever.index(docs);
        System.out.println("Indexed " + docs.size() + " chunks from " + Citations.corpusFiles(corpus).size() + " corpus files.\n");

        switch (mode) {
            case EVALUATE -> evaluation.runAll();
            case ASK -> askCommand.ask(mode.value(args));
            case QUESTION -> evaluation.runOne(mode.value(args));
            case RETRIEVE_ONLY -> diagnostics.retrieveProbe(question(mode.value(args)));
            case DUMP_SOURCE -> diagnostics.dumpEmbedded(docs, mode.value(args));
            case COMPARE_RETRIEVAL -> evaluation.compareRetrieval();
        }
    }

    private EvaluationQuestion question(String id) {
        return questionSet.byId(id).orElseThrow(() -> new UnknownQuestionException(id));
    }
}
