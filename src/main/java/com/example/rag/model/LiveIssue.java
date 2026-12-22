package com.example.rag.model;

public record LiveIssue(int number, String title, String state, String updatedAt, String url, String excerpt) {
}
