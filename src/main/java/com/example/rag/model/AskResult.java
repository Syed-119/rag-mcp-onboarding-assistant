package com.example.rag.model;

import java.util.List;

public record AskResult(String question, Answer answer, List<String> citations, String citationStatus, double costUsd) {
}
