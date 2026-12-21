package com.example.rag;

import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Indexes the corpus, asks the six evidence questions, and writes console + evidence/ + README output. */
@Component
class EvidenceRunner implements CommandLineRunner {

    static final String[] QUESTIONS = {
            "How do I build the project from source?",
            "How do I run the full test suite?",
            "What is the branching and pull request process for contributing?",
            "How do I write a custom extension in JUnit Jupiter?",
            "Which extension points (callback interfaces) can a custom extension implement?",
            "How do I register a custom extension so that JUnit uses it?"
    };
    private static final double IN_RATE = 0.10 / 1_000_000.0;   // $ per input token  (Haiku 5.5)
    private static final double OUT_RATE = 0.50 / 1_000_000.0;  // $ per output token (Haiku 5.5)
    private static final Pattern CITE = Pattern.compile("[\\w./-]+\\.(?:md|adoc)");
    private static final String SEP = "======================================================================";
    private static final String BUILD = "2026-10-23f";  // bump when code changes, so a stale run is obvious
    private static final String MISSING_KEY = """
            ANTHROPIC_API_KEY is not set.
            This mode needs an Anthropic API key for the chat model (embeddings are local and free).
            Export your key and re-run, e.g.:
                export ANTHROPIC_API_KEY=sk-ant-...
                mvn spring-boot:run""";

    private final HybridRetriever retriever;
    private final RetrievalPipeline pipeline;
    private final int maxTokens;
    private final int only;           // 1..6 runs a single question probe (no files written); 0 runs all six
    private final int retrieveOnly;   // 1..6 prints the retrieved chunks and exits (no chat, no key)
    private final String dumpSource;  // non-empty: print the exact embedded text of every chunk from that source
    private final boolean compareRetrieval;
    private final String apiKey;
    private final Path corpus = Path.of("corpus");

    EvidenceRunner(HybridRetriever retriever, RetrievalPipeline pipeline,
                   @Value("${spring.ai.anthropic.chat.options.max-tokens}") int maxTokens,
                   @Value("${evidence.only:0}") int only,
                   @Value("${evidence.retrieve-only:0}") int retrieveOnly,
                   @Value("${evidence.dump-source:}") String dumpSource,
                   @Value("${evidence.compare-retrieval:false}") boolean compareRetrieval,
                   @Value("${spring.ai.anthropic.api-key:}") String apiKey) {
        this.retriever = retriever;
        this.pipeline = pipeline;
        this.maxTokens = maxTokens;
        this.only = only;
        this.retrieveOnly = retrieveOnly;
        this.dumpSource = dumpSource;
        this.compareRetrieval = compareRetrieval;
        this.apiKey = apiKey;
    }

    @Override
    public void run(String... args) throws IOException {
        if (needsChatModel() && apiKey.isBlank()) {
            throw new IllegalStateException(MISSING_KEY);
        }
        System.out.println("EvidenceRunner build " + BUILD
                + " — join-blocks text extraction, throw-on-empty, citation fails on zero.\n");
        List<Document> docs = Chunker.load(corpus);
        retriever.index(docs);
        Set<String> realFiles = corpusFiles();
        System.out.println("Indexed " + docs.size() + " chunks from " + realFiles.size() + " corpus files.");
        long readmeChunks = docs.stream().filter(d -> "README.md".equals(d.getMetadata().get("source"))).count();
        System.out.println("Chunks indexed from README.md: " + readmeChunks + "\n");

        if (compareRetrieval) {
            String report = RetrievalComparison.report(retriever, QUESTIONS);
            System.out.println(report);
            Files.createDirectories(Path.of("evidence"));
            Files.writeString(Path.of("evidence/retrieval-comparison.md"), report);
            return;
        }
        if (!dumpSource.isBlank()) {
            dumpEmbedded(docs, dumpSource);
            return;
        }
        if (retrieveOnly >= 1 && retrieveOnly <= QUESTIONS.length) {
            retrieveProbe(QUESTIONS[retrieveOnly - 1], retrieveOnly);
            return;
        }

        boolean single = only >= 1 && only <= QUESTIONS.length;
        int from = single ? only - 1 : 0, to = single ? only : QUESTIONS.length;
        if (single) System.out.println(">>> SINGLE-QUESTION PROBE: running only Q" + only + " (evidence/ and README not written)\n");

        StringBuilder answersMd = new StringBuilder("# Evidence — Answers\n\n");
        List<String[]> rows = new ArrayList<>();
        List<String> flags = new ArrayList<>();
        long totalIn = 0, totalOut = 0;

        for (int i = from; i < to; i++) {
            RetrievalPipeline.Answer a = pipeline.ask(QUESTIONS[i], single);  // raw dump printed in probe mode
            long in = ((Number) a.usage().getPromptTokens()).longValue();
            long out = ((Number) a.usage().getCompletionTokens()).longValue();
            totalIn += in;
            totalOut += out;

            List<String> cited = citations(a.body());
            List<String> unresolved = cited.stream().filter(c -> !resolves(c, realFiles)).toList();
            String citeStatus = cited.isEmpty() ? "NO — no citations found"
                    : unresolved.isEmpty() ? "yes" : "NO — unresolved: " + String.join(", ", unresolved);
            List<String> chunkFiles = a.chunks().stream().map(d -> (String) d.getMetadata().get("source")).distinct().toList();

            String block = block(i + 1, QUESTIONS[i], a, cited, citeStatus, in, out);
            System.out.println(block);
            answersMd.append(block).append('\n');

            rows.add(new String[]{QUESTIONS[i], citeStatus});
            if (cited.isEmpty())
                flags.add("Q" + (i + 1) + ": no citations found in the answer (citation check fails).");
            if (out == maxTokens)
                flags.add("Q" + (i + 1) + ": completion tokens equal max-tokens (" + maxTokens + ") — answer may be truncated.");
            if (chunkFiles.size() == 1)
                flags.add("Q" + (i + 1) + ": all retrieved chunks came from a single file (" + chunkFiles.get(0) + ").");
        }

        double cost = totalIn * IN_RATE + totalOut * OUT_RATE;
        String summary = String.format(Locale.US,
                "Total prompt (input) tokens:      %d%nTotal completion (output) tokens: %d%nRun cost @ Claude Haiku 5.5 ($0.10/M in, $0.50/M out): $%.4f%n",
                totalIn, totalOut, cost);
        System.out.println(SEP + "\n" + summary);

        if (single) {
            System.out.println("(probe run — evidence/ and README not written)");
            return;
        }
        Files.createDirectories(Path.of("evidence"));
        Files.writeString(Path.of("evidence/answers.md"), answersMd + "\n## Run totals\n\n```\n" + summary + "```\n");
        Files.writeString(Path.of("evidence/results.md"), results(rows, flags));
        updateReadme(summary);
    }

    private boolean needsChatModel() {
        boolean retrieveOnlyMode = retrieveOnly >= 1 && retrieveOnly <= QUESTIONS.length;
        return !compareRetrieval && dumpSource.isBlank() && !retrieveOnlyMode;
    }

    /** Local-only diagnostic: print the EXACT string sent to the embedding model for each chunk of a source. */
    private static void dumpEmbedded(List<Document> docs, String source) {
        System.out.println(">>> DUMP embedded text for source=" + source + " (exact bytes sent to the embedder)\n");
        int k = 0;
        for (Document d : docs) {
            if (source.equals(d.getMetadata().get("source"))) {
                System.out.println("----- chunk " + (++k) + "  (heading metadata = " + d.getMetadata().get("heading") + ") -----");
                System.out.println(">>>EMBED START<<<");
                System.out.println(d.getText());
                System.out.println(">>>EMBED END<<<");
                System.out.println("embedded length = " + d.getText().length() + "\n");
            }
        }
        if (k == 0) System.out.println("(no chunks indexed from that source)");
    }

    /** Local-only diagnostic: show which chunks a question retrieves, with source + heading path. */
    private void retrieveProbe(String q, int n) {
        System.out.println(">>> RETRIEVE-ONLY PROBE for Q" + n + ": " + q);
        System.out.println("(retrieval only — no chat call, no API key)\n");
        List<Document> top = pipeline.retrieve(q);
        for (int k = 0; k < top.size(); k++) {
            Document d = top.get(k);
            String text = d.getText().replace('\n', ' ');
            System.out.println("[" + (k + 1) + "] source=" + d.getMetadata().get("source"));
            System.out.println("    heading=" + d.getMetadata().get("heading"));
            System.out.println("    preview=" + text.substring(0, Math.min(140, text.length())) + "...\n");
        }
    }

    private Set<String> corpusFiles() throws IOException {
        try (Stream<Path> s = Files.walk(corpus)) {
            return s.filter(Files::isRegularFile).map(p -> corpus.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
    }

    private static List<String> citations(String answer) {
        Matcher m = CITE.matcher(answer);
        LinkedHashSet<String> set = new LinkedHashSet<>();
        while (m.find()) set.add(m.group());
        return new ArrayList<>(set);
    }

    private static boolean resolves(String citation, Set<String> realFiles) {
        return realFiles.stream().anyMatch(f -> f.equals(citation) || f.endsWith("/" + citation));
    }

    private static String block(int n, String q, RetrievalPipeline.Answer a,
                                List<String> cited, String citeStatus, long in, long out) {
        return SEP + "\n## Q" + n + ". " + q + "\n\n### Answer\n" + (a.body().isBlank() ? "(empty)" : a.body().strip())
                + "\n\n### Cited files\n" + (cited.isEmpty() ? "(none)" : String.join(", ", cited))
                + "\n\n- Chunks used: " + a.chunks().size() + "\n- Prompt tokens: " + in
                + "\n- Completion tokens: " + out
                + "\n- Citation check: " + citeStatus + "\n";
    }

    private static String results(List<String[]> rows, List<String> flags) {
        StringBuilder sb = new StringBuilder("# Evidence — Results\n\n");
        sb.append("| # | Question | Citation resolves (checked automatically) | Answer correct (fill in by hand) |\n");
        sb.append("|---|----------|--------------------------------------------|-----------------------------------|\n");
        for (int i = 0; i < rows.size(); i++) {
            sb.append("| ").append(i + 1).append(" | ").append(rows.get(i)[0].replace("|", "\\|"))
                    .append(" | ").append(rows.get(i)[1]).append(" | |\n");
        }
        sb.append("\n## Flags (checked automatically)\n\n");
        if (flags.isEmpty()) sb.append("None.\n");
        else flags.forEach(f -> sb.append("- ").append(f).append('\n'));
        return sb.toString();
    }

    private static void updateReadme(String summary) throws IOException {
        Path readme = Path.of("README.md");
        if (!Files.exists(readme)) return;
        String block = "<!--TOTALS-->\n```\n" + summary + "```\n<!--/TOTALS-->";
        String txt = Files.readString(readme)
                .replaceAll("(?s)<!--TOTALS-->.*?<!--/TOTALS-->", Matcher.quoteReplacement(block));
        Files.writeString(readme, txt);
    }
}
