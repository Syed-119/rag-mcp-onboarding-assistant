package com.example.rag.cli;

import com.example.rag.exception.InvalidOptionException;
import org.springframework.boot.ApplicationArguments;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum RunMode {

    EVALUATE(null, null, true),
    ASK("ask", "\"How do I run the tests?\"", true),
    QUESTION("question", "Q2", true),
    RETRIEVE_ONLY("retrieve-only", "Q2", false),
    DUMP_SOURCE("dump-source", "README.md", false),
    COMPARE_RETRIEVAL("compare-retrieval", null, false);

    private final String option;
    private final String exampleValue;
    private final boolean needsChatModel;

    RunMode(String option, String exampleValue, boolean needsChatModel) {
        this.option = option;
        this.exampleValue = exampleValue;
        this.needsChatModel = needsChatModel;
    }

    public static RunMode from(ApplicationArguments args) {
        List<RunMode> chosen = Arrays.stream(values())
                .filter(mode -> mode.option != null && args.containsOption(mode.option))
                .toList();
        if (chosen.size() > 1) {
            throw new InvalidOptionException("Use only one of " + chosen.stream().map(m -> "--" + m.option).collect(Collectors.joining(", ")));
        }
        RunMode mode = chosen.isEmpty() ? EVALUATE : chosen.getFirst();
        if (mode.exampleValue != null) {
            mode.value(args);
        }
        return mode;
    }

    public String value(ApplicationArguments args) {
        List<String> values = args.getOptionValues(option);
        if (values == null || values.size() != 1 || values.getFirst().isBlank()) {
            throw new InvalidOptionException("--" + option + " needs one value, e.g. --" + option + "=" + exampleValue);
        }
        return values.getFirst().strip();
    }

    public boolean needsChatModel() {
        return needsChatModel;
    }
}
