package com.example.mcp.tools;

import com.example.mcp.model.SourceFile;
import com.example.mcp.model.SourceIssue;
import com.example.mcp.source.DocumentSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class FakeDocumentSource implements DocumentSource {

    final Map<String, SourceFile> files = new HashMap<>();
    final Map<String, String> changedAt = new HashMap<>();
    final List<SourceIssue> issues = new ArrayList<>();
    final List<String> searchedTerms = new ArrayList<>();
    final List<Integer> searchedLimits = new ArrayList<>();
    int calls;

    @Override
    public SourceFile file(String path) {
        calls++;
        return files.get(path);
    }

    @Override
    public String lastChangedAt(String path) {
        calls++;
        return changedAt.get(path);
    }

    @Override
    public List<SourceIssue> searchIssues(String terms, int limit) {
        calls++;
        searchedTerms.add(terms);
        searchedLimits.add(limit);
        return issues;
    }
}
