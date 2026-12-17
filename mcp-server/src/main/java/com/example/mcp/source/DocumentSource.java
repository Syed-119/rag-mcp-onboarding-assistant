package com.example.mcp.source;

import com.example.mcp.model.SourceFile;
import com.example.mcp.model.SourceIssue;

import java.util.List;

public interface DocumentSource {

    SourceFile file(String path);

    String lastChangedAt(String path);

    List<SourceIssue> searchIssues(String terms, int limit);
}
