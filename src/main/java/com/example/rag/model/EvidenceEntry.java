package com.example.rag.model;

import java.util.List;

public record EvidenceEntry(String id, String question, String answer, List<String> citedFiles, String citationStatus,
                            int chunksUsed, long inputTokens, long outputTokens, LiveSummary live) {

    public static EvidenceEntry of(QuestionResult result) {
        Answer answer = result.answer();
        return new EvidenceEntry(result.question().id(), result.question().question(), answer.body(), result.citations(),
                result.citationStatus(), answer.chunks().size(), answer.inputTokens(), answer.outputTokens(),
                LiveSummary.of(answer.live()));
    }
}
