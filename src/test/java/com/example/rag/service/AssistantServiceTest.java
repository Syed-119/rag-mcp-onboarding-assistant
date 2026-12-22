package com.example.rag.service;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.config.CorpusProperties;
import com.example.rag.config.PricingProperties;
import com.example.rag.evaluation.Citations;
import com.example.rag.model.Answer;
import com.example.rag.model.LiveContext;
import com.example.rag.model.AskResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssistantServiceTest {

    private final RetrievalPipeline pipeline = mock(RetrievalPipeline.class);
    private final AssistantService assistant = new AssistantService(pipeline,
            new CorpusProperties(Path.of("corpus")), new PricingProperties(0.10, 0.50));

    @Test
    void returnsTheAnswerWithCheckedCitationsAndCost() throws Exception {
        when(pipeline.ask("How do I build?")).thenReturn(
                new Answer("Run ./gradlew build (source: README.md :: Building from Source)", List.of(), 5000, 300, "", LiveContext.indexedOnly(List.of())));

        AskResult result = assistant.ask("How do I build?");

        assertThat(result.citations()).containsExactly("README.md");
        assertThat(result.citationStatus()).isEqualTo(Citations.RESOLVED);
        assertThat(result.costUsd()).isCloseTo(0.00065, within(1e-9));
    }

    @Test
    void flagsCitationsThatAreNotInTheCorpus() throws Exception {
        when(pipeline.ask("q")).thenReturn(new Answer("See made-up.md", List.of(), 10, 5, "", LiveContext.indexedOnly(List.of())));

        assertThat(assistant.ask("q").citationStatus()).isEqualTo("NO — unresolved: made-up.md");
    }
}
