package com.example.rag.exception;

public class LiveSourceUnavailableException extends RuntimeException {

    public LiveSourceUnavailableException(String message) {
        super(message);
    }
}
