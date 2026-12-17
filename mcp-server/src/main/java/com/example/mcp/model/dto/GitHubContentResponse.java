package com.example.mcp.model.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GitHubContentResponse(String type, String path, String sha, String content,
                                    @JsonProperty("html_url") String htmlUrl) {
}
