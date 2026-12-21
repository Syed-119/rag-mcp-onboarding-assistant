package com.example.rag.evaluation;

import com.example.rag.config.PricingProperties;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

final class EvaluationReport {

    static final String SEPARATOR = "======================================================================";
    private static final String TOTALS_BLOCK = "(?s)<!--TOTALS-->.*?<!--/TOTALS-->";

    private EvaluationReport() {}

    record Row(String question, String citationStatus) {}

    static String block(String id, String question, String answer, List<String> cited, String citationStatus,
                        int chunksUsed, long inputTokens, long outputTokens) {
        return SEPARATOR + "\n## " + id + ". " + question + "\n\n### Answer\n" + (answer.isBlank() ? "(empty)" : answer.strip())
                + "\n\n### Cited files\n" + (cited.isEmpty() ? "(none)" : String.join(", ", cited))
                + "\n\n- Chunks used: " + chunksUsed + "\n- Prompt tokens: " + inputTokens
                + "\n- Completion tokens: " + outputTokens
                + "\n- Citation check: " + citationStatus + "\n";
    }

    static String answersFile(List<String> blocks, String summary) {
        StringBuilder md = new StringBuilder("# Evidence — Answers\n\n");
        blocks.forEach(b -> md.append(b).append('\n'));
        return md + "\n## Run totals\n\n```\n" + summary + "```\n";
    }

    static String resultsFile(List<Row> rows, List<String> flags) {
        StringBuilder md = new StringBuilder("# Evidence — Results\n\n");
        md.append("| # | Question | Citation resolves (checked automatically) | Answer correct (fill in by hand) |\n");
        md.append("|---|----------|--------------------------------------------|-----------------------------------|\n");
        for (int i = 0; i < rows.size(); i++) {
            md.append("| ").append(i + 1).append(" | ").append(rows.get(i).question().replace("|", "\\|"))
                    .append(" | ").append(rows.get(i).citationStatus()).append(" | |\n");
        }
        md.append("\n## Flags (checked automatically)\n\n");
        if (flags.isEmpty()) {
            md.append("None.\n");
        } else {
            flags.forEach(f -> md.append("- ").append(f).append('\n'));
        }
        return md.toString();
    }

    static String summary(long inputTokens, long outputTokens, PricingProperties pricing) {
        return String.format(Locale.US,
                "Total prompt (input) tokens:      %d\nTotal completion (output) tokens: %d\nRun cost @ Claude Haiku 5.5 ($%.2f/M in, $%.2f/M out): $%.4f\n",
                inputTokens, outputTokens, pricing.inputUsdPerMillionTokens(), pricing.outputUsdPerMillionTokens(),
                pricing.costUsd(inputTokens, outputTokens));
    }

    static String withTotals(String readme, String summary) {
        String block = "<!--TOTALS-->\n```\n" + summary + "```\n<!--/TOTALS-->";
        return readme.replaceAll(TOTALS_BLOCK, Matcher.quoteReplacement(block));
    }
}
