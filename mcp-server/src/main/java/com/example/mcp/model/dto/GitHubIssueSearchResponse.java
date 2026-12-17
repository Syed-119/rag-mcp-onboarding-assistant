package com.example.mcp.model.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubIssueSearchResponse(List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(int number, String title, String state,
                       @JsonProperty("updated_at") String updatedAt,
                       @JsonProperty("html_url") String htmlUrl,
                       String body) {
    }
}
