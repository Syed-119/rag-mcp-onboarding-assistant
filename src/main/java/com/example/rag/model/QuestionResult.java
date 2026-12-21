package com.example.rag.model;

import java.util.List;

public record QuestionResult(EvaluationQuestion question, Answer answer, List<String> citations, String citationStatus, List<String> flags) {
}
