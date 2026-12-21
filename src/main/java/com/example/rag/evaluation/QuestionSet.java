package com.example.rag.evaluation;

import com.example.rag.config.EvaluationProperties;
import com.example.rag.exception.InvalidQuestionSetException;
import com.example.rag.model.EvaluationQuestion;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class QuestionSet {

    private static final String QUESTIONS = "questions";
    private static final String ID = "id";
    private static final String QUESTION = "question";
    private static final String ANSWER_EVIDENCE = "answer-evidence";

    private final Path file;
    private List<EvaluationQuestion> questions;

    public QuestionSet(EvaluationProperties props) {
        this.file = props.questions();
    }

    public List<EvaluationQuestion> all() {
        if (questions == null) {
            questions = load(file);
        }
        return questions;
    }

    public Optional<EvaluationQuestion> byId(String id) {
        return all().stream().filter(q -> q.id().equalsIgnoreCase(id)).findFirst();
    }

    static List<EvaluationQuestion> load(Path file) {
        try {
            return parse(Files.readString(file));
        } catch (IOException e) {
            throw new InvalidQuestionSetException("Cannot read the question set at " + file, e);
        }
    }

    static List<EvaluationQuestion> parse(String yaml) {
        Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
        if (!(root instanceof Map<?, ?> map) || !(map.get(QUESTIONS) instanceof List<?> entries) || entries.isEmpty()) {
            throw new InvalidQuestionSetException("The question set needs a non-empty '" + QUESTIONS + "' list");
        }
        Set<String> seenIds = new HashSet<>();
        return entries.stream().map(entry -> toQuestion(entry, seenIds)).toList();
    }

    private static EvaluationQuestion toQuestion(Object entry, Set<String> seenIds) {
        if (!(entry instanceof Map<?, ?> fields)) {
            throw new InvalidQuestionSetException("Each question must be a map with '" + ID + "' and '" + QUESTION + "'");
        }
        String id = requiredText(fields, ID);
        if (!seenIds.add(id.toUpperCase())) {
            throw new InvalidQuestionSetException("Duplicate question id " + id);
        }
        return new EvaluationQuestion(id, requiredText(fields, QUESTION), evidence(fields, id));
    }

    private static String requiredText(Map<?, ?> fields, String key) {
        if (!(fields.get(key) instanceof String text) || text.isBlank()) {
            throw new InvalidQuestionSetException("Every question needs a non-blank '" + key + "'");
        }
        return text.strip();
    }

    private static List<String> evidence(Map<?, ?> fields, String id) {
        Object value = fields.get(ANSWER_EVIDENCE);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> items) || !items.stream().allMatch(String.class::isInstance)) {
            throw new InvalidQuestionSetException("'" + ANSWER_EVIDENCE + "' for " + id + " must be a list of text");
        }
        return items.stream().map(String.class::cast).toList();
    }
}
