package com.example.rag.model;

import org.springframework.ai.document.Document;

import java.util.List;

public record RetrievalProbe(EvaluationQuestion question, List<Document> chunks) {
}
