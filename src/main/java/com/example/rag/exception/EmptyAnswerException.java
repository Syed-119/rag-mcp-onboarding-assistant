package com.example.rag.exception;

public class EmptyAnswerException extends RuntimeException {

    public EmptyAnswerException(String responseBlocks) {
        super("The model returned an empty answer.\n" + responseBlocks);
    }
}
