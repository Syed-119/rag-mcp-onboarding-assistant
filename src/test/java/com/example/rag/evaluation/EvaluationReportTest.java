package com.example.rag.evaluation;

import com.example.rag.config.PricingProperties;
import com.example.rag.model.EvidenceEntry;
import com.example.rag.model.LiveContext;
import com.example.rag.model.LiveSummary;
import com.example.rag.model.RefreshedFile;
import com.example.rag.model.ToolCall;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluationReportTest {

    private static final PricingProperties HAIKU = new PricingProperties(0.10, 0.50);

    @Test
    void formatsAnswerBlocksExactlyLikeThePilotEvidence() throws IOException {
        String block = EvaluationReport.render(new EvidenceEntry("Q2", "How do I run the full test suite?",
                "I don't know based on the provided documentation.", List.of(), Citations.NONE_FOUND, 5, 5157, 340,
                LiveSummary.notChecked()));

        assertThat(Files.readString(Path.of("evidence/answers.md"))).contains(block);
    }

    @Test
    void formatsTheResultsTableExactlyLikeThePilotEvidence() throws IOException {
        List<EvaluationReport.Row> rows = List.of(
                new EvaluationReport.Row("How do I build the project from source?", "yes"),
                new EvaluationReport.Row("How do I run the full test suite?", "NO — no citations found"),
                new EvaluationReport.Row("What is the branching and pull request process for contributing?", "yes"),
                new EvaluationReport.Row("How do I write a custom extension in JUnit Jupiter?", "NO — no citations found"),
                new EvaluationReport.Row("Which extension points (callback interfaces) can a custom extension implement?", "yes"),
                new EvaluationReport.Row("How do I register a custom extension so that JUnit uses it?", "yes"));
        List<String> flags = List.of(
                "Q2: no citations found in the answer (citation check fails).",
                "Q4: no citations found in the answer (citation check fails).");

        assertThat(EvaluationReport.resultsFile(rows, flags)).isEqualTo(Files.readString(Path.of("evidence/results.md")));
    }

    @Test
    void formatsRunTotalsExactlyLikeTheReadme() throws IOException {
        assertThat(Files.readString(Path.of("README.md"))).contains(EvaluationReport.summary(31365, 4854, HAIKU));
    }

    @Test
    void replacesOnlyTheTotalsBlockInTheReadme() {
        String readme = "intro\n<!--TOTALS-->\nold\n<!--/TOTALS-->\noutro\n";

        assertThat(EvaluationReport.withTotals(readme, "new\n"))
                .isEqualTo("intro\n<!--TOTALS-->\n```\nnew\n```\n<!--/TOTALS-->\noutro\n");
    }

    @Test
    void writesNoneWhenThereAreNoFlags() {
        assertThat(EvaluationReport.resultsFile(List.of(), List.of())).endsWith("## Flags (checked automatically)\n\nNone.\n");
    }

    @Test
    void addsALiveChecksLineOnlyWhenLiveChecksRan() {
        EvidenceEntry checked = new EvidenceEntry("Q1", "q", "a", List.of(), Citations.RESOLVED, 1, 1, 1,
                new LiveSummary(true, List.of("README.md"), 0, false));
        EvidenceEntry unchecked = new EvidenceEntry("Q1", "q", "a", List.of(), Citations.RESOLVED, 1, 1, 1, LiveSummary.notChecked());

        assertThat(EvaluationReport.render(checked)).endsWith("- Citation check: yes\n- Live checks: refreshed README.md, 0 issues\n");
        assertThat(EvaluationReport.render(unchecked)).endsWith("- Citation check: yes\n");
    }

    @Test
    void summarisesLiveChecksFromTheLiveContext() {
        LiveContext live = new LiveContext(List.of(), List.of(), List.of(new RefreshedFile("README.md", "a", "b")),
                List.of(new ToolCall("get_file_status", "README.md", "failed: timeout", 1)));

        assertThat(LiveSummary.of(live)).isEqualTo(new LiveSummary(true, List.of("README.md"), 0, true));
        assertThat(LiveSummary.of(LiveContext.indexedOnly(List.of()))).isEqualTo(LiveSummary.notChecked());
    }
}
