package com.example.mcp.model.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubCommitResponse(Commit commit) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Commit(Committer committer) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Committer(String date) {
    }
}
