package com.example.rag.service;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.EvaluationProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.EvidenceWriter;
import com.example.rag.evaluation.QuestionSet;
import com.example.rag.exception.UnknownQuestionException;
import com.example.rag.model.Answer;
import com.example.rag.model.LiveContext;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationResult;
import com.example.rag.retrieval.HybridRetriever;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.document.Document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EvaluationServiceTest {

    private static final int MAX_TOKENS = 2048;

    @TempDir
    Path dir;

    private final RetrievalPipeline pipeline = mock(RetrievalPipeline.class);
    private EvaluationService service;
    private Path readme;

    private static Document chunkFrom(String source) {
        return Document.builder().text("text").metadata(Map.of(ChunkMetadata.SOURCE, source)).build();
    }

    @BeforeEach
    void setUp() throws IOException {
        Path questions = dir.resolve("questions.yaml");
        Files.writeString(questions, """
                questions:
                  - {id: Q1, question: "How do I build?"}
                  - {id: Q2, question: "How do I run the tests?"}
                """);
        readme = dir.resolve("README.md");
        Files.writeString(readme, "intro\n<!--TOTALS-->\nold\n<!--/TOTALS-->\n");
        EvaluationProperties evaluation = new EvaluationProperties(questions, dir.resolve("evidence"), readme);
        service = new EvaluationService(pipeline, mock(HybridRetriever.class), new QuestionSet(evaluation),
                new EvidenceWriter(evaluation), new CorpusProperties(Path.of("corpus")), new PricingProperties(0.10, 0.50), MAX_TOKENS);

        when(pipeline.ask("How do I build?")).thenReturn(new Answer("Run ./gradlew build (source: README.md :: Build)",
                List.of(chunkFrom("README.md"), chunkFrom("CONTRIBUTING.md")), 1000, 100, "", LiveContext.indexedOnly(List.of())));
        when(pipeline.ask("How do I run the tests?")).thenReturn(new Answer("I don't know based on the provided documentation.",
                List.of(chunkFrom("README.md")), 2000, MAX_TOKENS, "", LiveContext.indexedOnly(List.of())));
    }

    @Test
    void totalsTokensAndCostAcrossQuestions() throws IOException {
        EvaluationResult result = service.evaluateAndRecord();

        assertThat(result.questions()).hasSize(2);
        assertThat(result.inputTokens()).isEqualTo(3000);
        assertThat(result.outputTokens()).isEqualTo(100 + MAX_TOKENS);
    }

    @Test
    void flagsMissingCitationsTruncationAndSingleFileRetrieval() throws IOException {
        EvaluationResult result = service.evaluateAndRecord();

        assertThat(result.questions().get(0).flags()).isEmpty();
        assertThat(result.questions().get(1).flags()).containsExactly(
                "Q2: no citations found in the answer (citation check fails).",
                "Q2: completion tokens equal max-tokens (2048) — answer may be truncated.",
                "Q2: all retrieved chunks came from a single file (README.md).");
    }

    @Test
    void writesTheEvidenceFilesAndReadmeTotals() throws IOException {
        service.evaluateAndRecord();

        assertThat(dir.resolve("evidence/answers.md")).content().contains("## Q1. How do I build?");
        assertThat(dir.resolve("evidence/results.md")).content().contains("| 2 | How do I run the tests? | NO — no citations found | |");
        assertThat(readme).content().contains("Total prompt (input) tokens:      3000").doesNotContain("old");
    }

    @Test
    void evaluatesOneQuestionWithoutWritingFiles() throws IOException {
        EvaluationResult result = service.evaluateOne("q1");

        assertThat(result.questions()).extracting(r -> r.question().id()).containsExactly("Q1");
        assertThat(dir.resolve("evidence")).doesNotExist();
    }

    @Test
    void rejectsAnUnknownQuestionId() {
        assertThatThrownBy(() -> service.evaluateOne("Q9")).isInstanceOf(UnknownQuestionException.class);
    }
}
