package com.example.rag.model;

import java.util.List;

public record EvaluationResult(List<QuestionResult> questions, long inputTokens, long outputTokens, double costUsd) {
}
