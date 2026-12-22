package com.example.rag.model;

import java.util.List;

public record EvaluationQuestion(String id, String question, List<String> answerEvidence) {
}
