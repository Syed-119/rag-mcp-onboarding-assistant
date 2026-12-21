package com.example.rag.cli;

import com.example.rag.exception.InvalidOptionException;
import org.springframework.boot.ApplicationArguments;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public enum RunMode {

    EVALUATE(null, false, true),
    QUESTION("question", true, true),
    RETRIEVE_ONLY("retrieve-only", true, false),
    DUMP_SOURCE("dump-source", true, false),
    COMPARE_RETRIEVAL("compare-retrieval", false, false);

    private final String option;
    private final boolean takesValue;
    private final boolean needsChatModel;

    RunMode(String option, boolean takesValue, boolean needsChatModel) {
        this.option = option;
        this.takesValue = takesValue;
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
        if (mode.takesValue) {
            mode.value(args);
        }
        return mode;
    }

    public String value(ApplicationArguments args) {
        List<String> values = args.getOptionValues(option);
        if (values == null || values.size() != 1 || values.getFirst().isBlank()) {
            throw new InvalidOptionException("--" + option + " needs one value, e.g. --" + option + "=Q2");
        }
        return values.getFirst().strip();
    }

    public boolean needsChatModel() {
        return needsChatModel;
    }
}
