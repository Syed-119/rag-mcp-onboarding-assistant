package com.example.rag;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

import java.util.Arrays;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EvidenceApplication {

    public static void main(String[] args) {
        // Retrieve-only / dump diagnostics never call the chat model, so they don't need a key.
        boolean noKeyNeeded = Arrays.stream(args)
                .anyMatch(a -> a.startsWith("--evidence.retrieve-only") || a.startsWith("--evidence.dump-source")
                        || a.startsWith("--evidence.compare-retrieval"));
        String key = System.getenv("ANTHROPIC_API_KEY");
        if (!noKeyNeeded && (key == null || key.isBlank())) {
            System.err.println("""
                ERROR: ANTHROPIC_API_KEY is not set.
                This prototype needs an Anthropic API key for the chat model (embeddings are local and free).
                Export your key and re-run, e.g.:
                    export ANTHROPIC_API_KEY=sk-ant-...
                    mvn spring-boot:run""");
            System.exit(1);
        }
        SpringApplication.run(EvidenceApplication.class, args);
    }

    /** In-memory vector store backed by the local ONNX embedding model. */
    @Bean
    VectorStore vectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }
}
