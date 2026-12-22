package com.example.rag.exception;

public class NoContextRetrievedException extends RuntimeException {

    public NoContextRetrievedException(String question) {
        super("Retrieval returned no chunks for \"" + question + "\". Check that corpus.path points at the documentation.");
    }
}
