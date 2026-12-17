package com.example.rag;

import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;

/** Retrieve the top-5 chunks by cosine similarity, then answer strictly from them. */
@Component
class RetrievalPipeline {

    private static final String SYSTEM = """
            You answer questions about the JUnit 5 documentation using ONLY the context provided below.
            Rules:
            - Use only facts found in the context. Never use outside knowledge or guess.
            - For every claim, cite the source file and heading it came from, written as
              (source: <file> :: <heading>) using the exact file path shown in the context.
            - If the context does not support an answer, reply exactly with:
              I don't know based on the provided documentation.
              Do not soften or work around that refusal.""";

    private final VectorStore store;
    private final ChatModel chat;

    RetrievalPipeline(VectorStore store, ChatModel chat) {
        this.store = store;
        this.chat = chat;
    }

    List<Document> retrieve(String question) {
        return store.similaritySearch(SearchRequest.builder().query(question).topK(5).build());
    }

    Answer ask(String question, boolean dumpRaw) {
        List<Document> chunks = retrieve(question);
        String context = chunks.stream()
                .map(d -> "[source: " + d.getMetadata().get("source") + " :: " + d.getMetadata().get("heading") + "]\n"
                        + d.getText())
                .reduce((a, b) -> a + "\n\n----------\n\n" + b)
                .orElse("(no context retrieved)");

        // The ONLY step between the model call and the answer: call -> ChatResponse -> read each
        // content block's getText() -> join the non-blank ones. No converter, no .entity(), no JSON.
        ChatResponse response = chat.call(new Prompt(List.of(
                new SystemMessage(SYSTEM),
                new UserMessage("Context:\n\n" + context + "\n\nQuestion: " + question))));
        List<Generation> gens = response.getResults();
        String raw = gens.stream().map(g -> g.getOutput().getText())
                .filter(t -> t != null && !t.isBlank()).reduce((a, b) -> a + "\n" + b).orElse("");

        if (dumpRaw) {
            System.out.println(">>>RAW START<<<");
            System.out.println(raw);
            System.out.println(">>>RAW END<<<");
            System.out.println("raw length = " + raw.length());
            System.out.println(perBlock(gens));
        }
        if (raw.isBlank()) {
            throw new IllegalStateException("Empty answer from the model — refusing to write evidence.\n"
                    + perBlock(gens));
        }
        return new Answer(raw.strip(), chunks, response.getMetadata().getUsage(), perBlock(gens));
    }

    /** Each content block exactly as returned, before trimming/regex/citation parsing. */
    private static String perBlock(List<Generation> gens) {
        return "PER-BLOCK (" + gens.size() + " block(s)):\n" + gens.stream().map(g -> {
            String t = g.getOutput().getText();
            return "  [finishReason=" + g.getMetadata().getFinishReason()
                    + " textLen=" + (t == null ? -1 : t.length()) + "] text=<<<" + t + ">>>";
        }).reduce((a, b) -> a + "\n" + b).orElse("  (no generation blocks)");
    }

    record Answer(String body, List<Document> chunks, Usage usage, String rawBlocks) {}
}
