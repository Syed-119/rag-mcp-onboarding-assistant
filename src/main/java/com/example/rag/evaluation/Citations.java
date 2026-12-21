package com.example.rag.evaluation;

import com.example.rag.retrieval.Chunker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class Citations {

    public static final String RESOLVED = "yes";
    public static final String NONE_FOUND = "NO — no citations found";
    private static final String UNRESOLVED = "NO — unresolved: ";
    private static final Pattern CITED_FILE = Pattern.compile("[\\w./-]+(?:"
            + Chunker.DOC_EXTENSIONS.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")");

    private Citations() {}

    public static List<String> extract(String answer) {
        Matcher m = CITED_FILE.matcher(answer);
        Set<String> found = new LinkedHashSet<>();
        while (m.find()) {
            found.add(m.group());
        }
        return new ArrayList<>(found);
    }

    public static String status(List<String> cited, Set<String> corpusFiles) {
        if (cited.isEmpty()) {
            return NONE_FOUND;
        }
        List<String> unresolved = cited.stream().filter(c -> !resolves(c, corpusFiles)).toList();
        return unresolved.isEmpty() ? RESOLVED : UNRESOLVED + String.join(", ", unresolved);
    }

    public static Set<String> corpusFiles(Path corpus) throws IOException {
        try (Stream<Path> files = Files.walk(corpus)) {
            return files.filter(Files::isRegularFile)
                    .map(p -> corpus.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
    }

    static boolean resolves(String citation, Set<String> corpusFiles) {
        return corpusFiles.stream().anyMatch(f -> f.equals(citation) || f.endsWith("/" + citation));
    }
}
