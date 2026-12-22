package com.example.rag.evaluation;

import com.example.rag.config.EvaluationProperties;
import com.example.rag.exception.InvalidQuestionSetException;
import com.example.rag.model.EvaluationQuestion;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionSetTest {

    @Test
    void loadsThePilotQuestionsWithAnswerEvidence() {
        QuestionSet set = new QuestionSet(new EvaluationProperties(Path.of("evaluation/questions.yaml"), Path.of("evidence"), Path.of("README.md")));

        assertThat(set.all()).hasSize(6).allSatisfy(q -> assertThat(q.answerEvidence()).isNotEmpty());
        assertThat(set.byId("q6")).map(EvaluationQuestion::question)
                .hasValue("How do I register a custom extension so that JUnit uses it?");
    }

    @Test
    void parsesQuestionsAndTreatsMissingEvidenceAsEmpty() {
        List<EvaluationQuestion> questions = QuestionSet.parse("""
                questions:
                  - id: A1
                    question: "How do I tag a test?"
                    answer-evidence: ["@Tag"]
                  - id: A2
                    question: Where is the changelog?
                """);

        assertThat(questions).containsExactly(
                new EvaluationQuestion("A1", "How do I tag a test?", List.of("@Tag")),
                new EvaluationQuestion("A2", "Where is the changelog?", List.of()));
    }

    @Test
    void rejectsAFileWithoutQuestions() {
        assertThatThrownBy(() -> QuestionSet.parse("title: nothing here")).isInstanceOf(InvalidQuestionSetException.class);
    }

    @Test
    void rejectsQuestionsWithoutText() {
        assertThatThrownBy(() -> QuestionSet.parse("questions:\n  - id: A1\n")).isInstanceOf(InvalidQuestionSetException.class)
                .hasMessageContaining("question");
    }

    @Test
    void rejectsDuplicateIds() {
        assertThatThrownBy(() -> QuestionSet.parse("questions:\n  - {id: A1, question: one}\n  - {id: a1, question: two}\n"))
                .isInstanceOf(InvalidQuestionSetException.class).hasMessageContaining("Duplicate");
    }

    @Test
    void refusesToBuildArbitraryJavaObjects() {
        assertThatThrownBy(() -> QuestionSet.parse("questions: !!java.io.File [\"/etc/passwd\"]"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void reportsAMissingFileClearly() {
        assertThatThrownBy(() -> QuestionSet.load(Path.of("no/such/questions.yaml")))
                .isInstanceOf(InvalidQuestionSetException.class).hasMessageContaining("no/such/questions.yaml");
    }
}
