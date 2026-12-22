package com.example.rag.exception;

public class UnknownQuestionException extends RuntimeException {

    public UnknownQuestionException(String id) {
        super("No question with id " + id + " in the question set");
    }
}
