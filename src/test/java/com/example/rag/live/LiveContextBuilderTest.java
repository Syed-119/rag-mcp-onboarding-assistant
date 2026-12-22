package com.example.rag.live;

import com.example.rag.config.LiveProperties;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.LiveContext;
import com.example.rag.model.LiveFile;
import com.example.rag.model.LiveFileStatus;
import com.example.rag.model.LiveIssue;
import com.example.rag.model.RefreshedFile;
import com.example.rag.model.ToolCall;
import com.example.rag.model.ToolResult;
import com.example.rag.retrieval.HybridRetriever;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LiveContextBuilderTest {

    private static final String OLD = "b6b7d6910396c8dd6ddf04d1ff2f5f5f0e686265";
    private static final String NEW = "9b55ecff3a43b8571f6f76d5f41dd39708891c68";
    private static final String QUESTION = "How do I build the project?";

    private final RepoDocsClient client = mock(RepoDocsClient.class);
    private final EmbeddingModel embeddings = mock(EmbeddingModel.class);
    private final HybridRetriever retriever = mock(HybridRetriever.class);

    private LiveContextBuilder builder(boolean enabled, int maxIssues) {
        when(retriever.distinctiveWords(anyString(), anyInt())).thenReturn(List.of("build", "project"));
        return new LiveContextBuilder(client, retriever, embeddings, new LiveProperties(enabled, "repo-docs", maxIssues));
    }

    private static Document indexed(String source, String text) {
        return Document.builder().text(text).metadata(Map.of(ChunkMetadata.SOURCE, source, ChunkMetadata.VERSION, OLD)).build();
    }

    private static <T> ToolResult<T> ok(T value, String tool) {
        return new ToolResult<>(Optional.of(value), new ToolCall(tool, "arg", "ok", 1));
    }

    private void noIssues() {
        when(client.searchIssues(anyString(), anyInt())).thenReturn(ok(List.of(), RepoDocsClient.SEARCH_ISSUES));
    }

    @Test
    void returnsTheIndexedChunksUntouchedWhenLiveIsOff() {
        List<Document> retrieved = List.of(indexed("README.md", "old"));

        LiveContext context = builder(false, 3).build(QUESTION, retrieved);

        assertThat(context.chunks()).isSameAs(retrieved);
        verifyNoInteractions(client);
    }

    @Test
    void keepsChunksWhoseFileHasNotChanged() {
        List<Document> retrieved = List.of(indexed("README.md", "old"));
        when(client.fileStatus("README.md")).thenReturn(ok(new LiveFileStatus("README.md", OLD, "2026-10-01", "u"), RepoDocsClient.FILE_STATUS));
        noIssues();

        LiveContext context = builder(true, 3).build(QUESTION, retrieved);

        assertThat(context.chunks()).isEqualTo(retrieved);
        assertThat(context.refreshed()).isEmpty();
        verify(client, never()).file(anyString());
    }

    @Test
    void swapsAStaleChunkForTheMostRelevantLiveChunk() {
        List<Document> retrieved = List.of(indexed("CONTRIBUTING.md", "keep"), indexed("README.md", "old build text"));
        when(client.fileStatus("CONTRIBUTING.md")).thenReturn(ok(new LiveFileStatus("CONTRIBUTING.md", OLD, "d", "u"), RepoDocsClient.FILE_STATUS));
        when(client.fileStatus("README.md")).thenReturn(ok(new LiveFileStatus("README.md", NEW, "d", "u"), RepoDocsClient.FILE_STATUS));
        when(client.file("README.md")).thenReturn(ok(new LiveFile("README.md", NEW,
                "# Readme\n" + "sponsors ".repeat(400) + "\n## Building from Source\nRun ./gradlew build", "u"), RepoDocsClient.FILE));
        when(embeddings.embed(QUESTION)).thenReturn(new float[]{1, 0});
        when(embeddings.embed(contains("sponsors"))).thenReturn(new float[]{0, 1});
        when(embeddings.embed(contains("gradlew"))).thenReturn(new float[]{1, 0});
        noIssues();

        LiveContext context = builder(true, 3).build(QUESTION, retrieved);

        assertThat(context.chunks()).hasSize(2);
        assertThat(context.chunks().get(0).getText()).isEqualTo("keep");
        assertThat(context.chunks().get(1).getText()).contains("./gradlew build");
        assertThat(context.chunks().get(1).getMetadata()).containsEntry(ChunkMetadata.VERSION, NEW);
        assertThat(context.refreshed()).containsExactly(new RefreshedFile("README.md", OLD, NEW));
    }

    @Test
    void keepsTheIndexedChunkAndMarksTheContextDegradedWhenTheServerFails() {
        List<Document> retrieved = List.of(indexed("README.md", "old"));
        when(client.fileStatus("README.md")).thenReturn(new ToolResult<>(Optional.empty(),
                new ToolCall(RepoDocsClient.FILE_STATUS, "README.md", "failed: timeout", 15000)));
        noIssues();

        LiveContext context = builder(true, 3).build(QUESTION, retrieved);

        assertThat(context.chunks()).isEqualTo(retrieved);
        assertThat(context.degraded()).isTrue();
    }

    @Test
    void addsRecentIssues() {
        LiveIssue issue = new LiveIssue(1, "Build fails", "open", "2026-12-01", "https://github.com/o/r/issues/1", "x");
        when(client.fileStatus("README.md")).thenReturn(ok(new LiveFileStatus("README.md", OLD, "d", "u"), RepoDocsClient.FILE_STATUS));
        when(client.searchIssues("build OR project", 3)).thenReturn(ok(List.of(issue), RepoDocsClient.SEARCH_ISSUES));

        LiveContext context = builder(true, 3).build(QUESTION, List.of(indexed("README.md", "old")));

        assertThat(context.issues()).containsExactly(issue);
        assertThat(context.calls()).extracting(ToolCall::tool).containsExactly(RepoDocsClient.FILE_STATUS, RepoDocsClient.SEARCH_ISSUES);
    }

    @Test
    void skipsIssueSearchWhenItIsSwitchedOff() {
        when(client.fileStatus("README.md")).thenReturn(ok(new LiveFileStatus("README.md", OLD, "d", "u"), RepoDocsClient.FILE_STATUS));

        builder(true, 0).build(QUESTION, List.of(indexed("README.md", "old")));

        verify(client, never()).searchIssues(anyString(), anyInt());
    }

    @Test
    void searchesIssuesWithTheQuestionsMostDistinctiveWords() {
        assertThat(builder(true, 3).issueQuery(QUESTION)).isEqualTo("build OR project");
    }
}
