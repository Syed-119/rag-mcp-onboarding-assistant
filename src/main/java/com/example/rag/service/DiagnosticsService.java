package com.example.rag.service;

import com.example.rag.answering.RetrievalPipeline;
import com.example.rag.evaluation.QuestionSet;
import com.example.rag.exception.UnknownQuestionException;
import com.example.rag.model.ChunkMetadata;
import com.example.rag.model.EvaluationQuestion;
import com.example.rag.model.RetrievalProbe;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DiagnosticsService {

    private final RetrievalPipeline pipeline;
    private final QuestionSet questionSet;
    private final IndexService index;

    public RetrievalProbe retrieve(String questionId) {
        EvaluationQuestion question = questionSet.byId(questionId).orElseThrow(() -> new UnknownQuestionException(questionId));
        return new RetrievalProbe(question, pipeline.retrieve(question.question()));
    }

    public List<Document> chunksFrom(String source) {
        return index.indexedChunks().stream()
                .filter(d -> source.equals(d.getMetadata().get(ChunkMetadata.SOURCE)))
                .toList();
    }
}
