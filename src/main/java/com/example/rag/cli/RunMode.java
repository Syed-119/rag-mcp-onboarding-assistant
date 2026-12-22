package com.example.rag.cli;

import com.example.rag.exception.InvalidOptionException;
import org.springframework.boot.ApplicationArguments;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum RunMode {

    EVALUATE(null, null),
    ASK("ask", "\"How do I run the tests?\""),
    QUESTION("question", "Q2"),
    RETRIEVE_ONLY("retrieve-only", "Q2"),
    DUMP_SOURCE("dump-source", "README.md"),
    COMPARE_RETRIEVAL("compare-retrieval", null);

    private final String option;
    private final String exampleValue;

    RunMode(String option, String exampleValue) {
        this.option = option;
        this.exampleValue = exampleValue;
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
}
