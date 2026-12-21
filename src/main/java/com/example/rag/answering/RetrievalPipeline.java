package com.example.rag.answering;

import com.example.rag.model.ChunkMetadata;
import com.example.rag.retrieval.HybridRetriever;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RetrievalPipeline {

    private static final String SYSTEM = """
            You answer questions about the JUnit 5 documentation using ONLY the context provided below.
            Rules:
            - Use only facts found in the context. Never use outside knowledge or guess.
            - For every claim, cite the source file and heading it came from, written as
              (source: <file> :: <heading>) using the exact file path shown in the context.
            - If the context does not support an answer, reply exactly with:
              I don't know based on the provided documentation.
              Do not soften or work around that refusal.""";

    private final HybridRetriever retriever;
    private final ChatModel chat;

    RetrievalPipeline(HybridRetriever retriever, ChatModel chat) {
        this.retriever = retriever;
        this.chat = chat;
    }

    public List<Document> retrieve(String question) {
        return retriever.retrieve(question);
    }

    public Answer ask(String question, boolean dumpRaw) {
        List<Document> chunks = retrieve(question);
        String context = chunks.stream()
                .map(d -> "[source: " + d.getMetadata().get(ChunkMetadata.SOURCE) + " :: " + d.getMetadata().get(ChunkMetadata.HEADING) + "]\n"
                        + d.getText())
                .reduce((a, b) -> a + "\n\n----------\n\n" + b)
                .orElse("(no context retrieved)");

        ChatResponse response = chat.call(new Prompt(List.of(
                new SystemMessage(SYSTEM),
                new UserMessage("Context:\n\n" + context + "\n\nQuestion: " + question))));
        List<Generation> gens = response.getResults();
        String raw = joinNonBlankTextBlocks(gens);

        if (dumpRaw) {
            System.out.println(">>>RAW START<<<");
            System.out.println(raw);
            System.out.println(">>>RAW END<<<");
            System.out.println("raw length = " + raw.length());
            System.out.println(describeBlocks(gens));
        }
        if (raw.isBlank()) {
            throw new IllegalStateException("Empty answer from the model — refusing to write evidence.\n"
                    + describeBlocks(gens));
        }
        return new Answer(raw.strip(), chunks, response.getMetadata().getUsage(), describeBlocks(gens));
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

    public record Answer(String body, List<Document> chunks, Usage usage, String rawBlocks) {}
}
