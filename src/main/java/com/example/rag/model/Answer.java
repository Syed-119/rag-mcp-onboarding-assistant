package com.example.rag.model;

import org.springframework.ai.document.Document;

import java.util.List;

public record Answer(String body, List<Document> chunks, long inputTokens, long outputTokens, String responseBlocks,
                     LiveContext live) {
}
