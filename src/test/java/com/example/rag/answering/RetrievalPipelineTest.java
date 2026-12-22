package com.example.rag.answering;

import com.example.rag.exception.EmptyAnswerException;
import com.example.rag.exception.MissingApiKeyException;
import com.example.rag.exception.NoContextRetrievedException;
import com.example.rag.live.LiveContextBuilder;
import com.example.rag.model.Answer;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.LiveContext;
import com.example.rag.model.LiveIssue;
import com.example.rag.retrieval.HybridRetriever;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RetrievalPipelineTest {

    private final HybridRetriever retriever = mock(HybridRetriever.class);
    private final ChatModel chat = mock(ChatModel.class);
    private final LiveContextBuilder liveContext = mock(LiveContextBuilder.class);
    private final RetrievalPipeline pipeline = new RetrievalPipeline(retriever, chat, liveContext, "test-key");

    @BeforeEach
    void useIndexedChunksAsTheLiveContext() {
        when(liveContext.build(anyString(), anyList())).thenAnswer(call -> LiveContext.indexedOnly(call.getArgument(1)));
    }

    private static Document chunk() {
        return Document.builder().text("Run ./gradlew build")
                .metadata(Map.of(ChunkMetadata.SOURCE, "README.md", ChunkMetadata.HEADING, "README > Building from Source")).build();
    }

    private static ChatResponse response(String... blocks) {
        List<Generation> generations = Arrays.stream(blocks).map(b -> new Generation(new AssistantMessage(b))).toList();
        return ChatResponse.builder().generations(generations)
                .metadata(ChatResponseMetadata.builder().usage(new DefaultUsage(120, 30)).build()).build();
    }

    @Test
    void refusesToCallTheModelWithoutAnApiKey() {
        RetrievalPipeline withoutKey = new RetrievalPipeline(retriever, chat, liveContext, "");

        assertThatThrownBy(() -> withoutKey.ask("How do I build?")).isInstanceOf(MissingApiKeyException.class);
        verify(chat, never()).call(any(Prompt.class));
    }

    @Test
    void refusesToCallTheModelWithoutContext() {
        when(retriever.retrieve(anyString())).thenReturn(List.of());

        assertThatThrownBy(() -> pipeline.ask("How do I build?")).isInstanceOf(NoContextRetrievedException.class)
                .hasMessageContaining("corpus.path");
        verify(chat, never()).call(any(Prompt.class));
    }

    @Test
    void joinsTheTextBlocksAndKeepsTheTokenCounts() {
        when(retriever.retrieve(anyString())).thenReturn(List.of(chunk()));
        when(chat.call(any(Prompt.class))).thenReturn(response("", "Run ./gradlew build (source: README.md :: Building from Source)"));

        Answer answer = pipeline.ask("How do I build?");

        assertThat(answer.body()).isEqualTo("Run ./gradlew build (source: README.md :: Building from Source)");
        assertThat(answer.inputTokens()).isEqualTo(120);
        assertThat(answer.outputTokens()).isEqualTo(30);
    }

    @Test
    void reportsAnEmptyAnswer() {
        when(retriever.retrieve(anyString())).thenReturn(List.of(chunk()));
        when(chat.call(any(Prompt.class))).thenReturn(response("", " "));

        assertThatThrownBy(() -> pipeline.ask("How do I build?")).isInstanceOf(EmptyAnswerException.class);
    }

    @Test
    void putsLiveIssuesInThePromptWithTheirUrl() {
        LiveIssue issue = new LiveIssue(4322, "Timeout on CI", "open", "2025-02-17T17:40:10Z",
                "https://github.com/junit-team/junit-framework/issues/4322", "Seen twice");
        when(retriever.retrieve(anyString())).thenReturn(List.of(chunk()));
        when(liveContext.build(anyString(), anyList())).thenReturn(new LiveContext(List.of(chunk()), List.of(issue), List.of(), List.of()));
        when(chat.call(any(Prompt.class))).thenReturn(response("Answer"));

        Answer answer = pipeline.ask("Why do tests time out?");

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chat).call(prompt.capture());
        assertThat(prompt.getValue().getContents())
                .contains("[source: https://github.com/junit-team/junit-framework/issues/4322 :: issue #4322 Timeout on CI")
                .contains("[source: README.md :: README > Building from Source");
        assertThat(answer.live().issues()).containsExactly(issue);
    }
}
