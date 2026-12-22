package com.example.rag.model;

public record ToolCall(String tool, String argument, String outcome, long millis) {
}
