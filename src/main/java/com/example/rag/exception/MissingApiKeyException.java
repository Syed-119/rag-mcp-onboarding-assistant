package com.example.rag.exception;

public class MissingApiKeyException extends RuntimeException {

    public MissingApiKeyException() {
        super("""
                ANTHROPIC_API_KEY is not set.
                This mode needs an Anthropic API key for the chat model (embeddings are local and free).
                Export your key and re-run, e.g.:
                    export ANTHROPIC_API_KEY=sk-ant-...
                    mvn spring-boot:run""");
    }
}
