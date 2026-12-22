package com.example.rag.exception;

public class InvalidQuestionSetException extends RuntimeException {

    public InvalidQuestionSetException(String message) {
        super(message);
    }

    public InvalidQuestionSetException(String message, Throwable cause) {
        super(message, cause);
    }
}
