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
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class RetrievalPipeline {

    private static final String SYSTEM = """
            You answer questions about the JUnit 5 documentation using ONLY the context provided below.
            Rules:
            - Use only facts found in the context. Never use outside knowledge or guess.
            - For every claim, cite the source file and heading it came from, written as
              (source: <file> :: <heading>) using the exact file path shown in the context.
            - When a claim comes from a GitHub issue, cite the issue URL shown in the context instead.
            - If the context does not support an answer, reply exactly with:
              I don't know based on the provided documentation.
              Do not soften or work around that refusal.""";

    private static final String CHUNK_SEPARATOR = "\n\n----------\n\n";
    private static final int SHORT_VERSION = 7;

    private final HybridRetriever retriever;
    private final ChatModel chat;
    private final LiveContextBuilder liveContext;

    @Value("${spring.ai.anthropic.api-key:}")
    private final String apiKey;

    public List<Document> retrieve(String question) {
        return retriever.retrieve(question);
    }

    public Answer ask(String question) {
        if (apiKey.isBlank()) {
            throw new MissingApiKeyException();
        }
        List<Document> chunks = retrieve(question);
        if (chunks.isEmpty()) {
            throw new NoContextRetrievedException(question);
        }
        LiveContext live = liveContext.build(question, chunks);
        String context = Stream.concat(live.chunks().stream().map(RetrievalPipeline::label),
                        live.issues().stream().map(RetrievalPipeline::label))
                .collect(Collectors.joining(CHUNK_SEPARATOR));

        ChatResponse response = chat.call(new Prompt(List.of(
                new SystemMessage(SYSTEM),
                new UserMessage("Context:\n\n" + context + "\n\nQuestion: " + question))));
        List<Generation> gens = response.getResults();
        String raw = joinNonBlankTextBlocks(gens);

        if (raw.isBlank()) {
            throw new EmptyAnswerException(describeBlocks(gens));
        }
        Usage usage = response.getMetadata().getUsage();
        return new Answer(raw.strip(), live.chunks(), usage.getPromptTokens().longValue(), usage.getCompletionTokens().longValue(),
                describeBlocks(gens), live);
    }

    private static String label(Document chunk) {
        return "[source: " + chunk.getMetadata().get(ChunkMetadata.SOURCE) + " :: " + chunk.getMetadata().get(ChunkMetadata.HEADING)
                + " (version " + shortVersion(chunk) + ")]\n" + chunk.getText();
    }

    private static String label(LiveIssue issue) {
        return "[source: " + issue.url() + " :: issue #" + issue.number() + " " + issue.title()
                + " (" + issue.state() + ", updated " + issue.updatedAt() + ")]\n" + issue.excerpt();
    }

    private static String shortVersion(Document chunk) {
        String version = String.valueOf(chunk.getMetadata().get(ChunkMetadata.VERSION));
        return version.length() > SHORT_VERSION ? version.substring(0, SHORT_VERSION) : version;
    }

    private static String joinNonBlankTextBlocks(List<Generation> gens) {
        return gens.stream().map(g -> g.getOutput().getText())
                .filter(t -> t != null && !t.isBlank()).reduce((a, b) -> a + "\n" + b).orElse("");
    }

    private static String describeBlocks(List<Generation> gens) {
        return "PER-BLOCK (" + gens.size() + " block(s)):\n" + gens.stream().map(g -> {
            String t = g.getOutput().getText();
            return "  [finishReason=" + g.getMetadata().getFinishReason()
                    + " textLen=" + (t == null ? -1 : t.length()) + "] text=<<<" + t + ">>>";
        }).reduce((a, b) -> a + "\n" + b).orElse("  (no generation blocks)");
    }
}
