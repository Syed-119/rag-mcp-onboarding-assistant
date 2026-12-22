package com.example.rag.model;

import java.util.Optional;

public record ToolResult<T>(Optional<T> value, ToolCall call) {
}
