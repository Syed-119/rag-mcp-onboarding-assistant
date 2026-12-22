package com.example.rag.model;

import org.springframework.ai.document.Document;

import java.util.List;

public record LiveContext(List<Document> chunks, List<LiveIssue> issues, List<RefreshedFile> refreshed, List<ToolCall> calls) {

    private static final String OK = "ok";

    public static LiveContext indexedOnly(List<Document> chunks) {
        return new LiveContext(chunks, List.of(), List.of(), List.of());
    }

    public long callsTo(String tool) {
        return calls.stream().filter(c -> tool.equals(c.tool())).count();
    }

    public boolean checked() {
        return !calls.isEmpty();
    }

    public boolean degraded() {
        return calls.stream().anyMatch(c -> !OK.equals(c.outcome()));
    }
}
