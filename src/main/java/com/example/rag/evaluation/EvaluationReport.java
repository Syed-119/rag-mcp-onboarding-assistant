package com.example.rag.evaluation;

import com.example.rag.config.PricingProperties;
import com.example.rag.model.EvaluationResult;
import com.example.rag.model.EvidenceEntry;
import com.example.rag.model.LiveSummary;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

public final class EvaluationReport {

    public static final String SEPARATOR = "======================================================================";
    private static final String TOTALS_BLOCK = "(?s)<!--TOTALS-->.*?<!--/TOTALS-->";

    record Row(String question, String citationStatus) {}

    public static String render(EvidenceEntry entry) {
        String answer = entry.answer().isBlank() ? "(empty)" : entry.answer().strip();
        String cited = entry.citedFiles().isEmpty() ? "(none)" : String.join(", ", entry.citedFiles());
        return SEPARATOR + "\n## " + entry.id() + ". " + entry.question()
                + "\n\n### Answer\n" + answer
                + "\n\n### Cited files\n" + cited
                + "\n\n- Chunks used: " + entry.chunksUsed()
                + "\n- Prompt tokens: " + entry.inputTokens()
                + "\n- Completion tokens: " + entry.outputTokens()
                + "\n- Citation check: " + entry.citationStatus() + "\n"
                + render(entry.live());
    }

    private static String render(LiveSummary live) {
        if (!live.checked()) {
            return "";
        }
        String refreshed = live.refreshedFiles().isEmpty() ? "none" : String.join(", ", live.refreshedFiles());
        return "- Live checks: refreshed " + refreshed + ", " + live.issues() + " issues"
                + (live.degraded() ? ", some calls failed" : "") + "\n";
    }

    static String answersFile(EvaluationResult result, String summary) {
        return answersFile(result.questions().stream().map(EvidenceEntry::of).map(EvaluationReport::render).toList(), summary);
    }

    static String answersFile(List<String> blocks, String summary) {
        StringBuilder md = new StringBuilder("# Evidence — Answers\n\n");
        blocks.forEach(b -> md.append(b).append('\n'));
        return md + "\n## Run totals\n\n```\n" + summary + "```\n";
    }

    static String resultsFile(EvaluationResult result) {
        List<Row> rows = result.questions().stream().map(r -> new Row(r.question().question(), r.citationStatus())).toList();
        List<String> flags = result.questions().stream().flatMap(r -> r.flags().stream()).toList();
        return resultsFile(rows, flags);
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

    public static String summary(EvaluationResult result, PricingProperties pricing) {
        return summary(result.inputTokens(), result.outputTokens(), pricing);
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
