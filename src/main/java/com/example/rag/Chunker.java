package com.example.rag;

import org.springframework.ai.document.Document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Loads a corpus of .md / .adoc files and splits each into ~800-token (~3200-char) overlapping
 * chunks. Markdown ("#") and AsciiDoc ("=") headings are detected. For every chunk the embedded
 * text STARTS WITH the document title and the full heading path(s) the chunk's window spans, then
 * the chunk body — so heading-shaped questions match the section even when a sliding window carries
 * text from several sections. The same heading context is kept in metadata for citations.
 */
final class Chunker {

    private static final int SIZE = 3200;      // ~800 tokens
    private static final int OVERLAP = 300;
    private static final Pattern HEADING = Pattern.compile("^(#{1,6}|={1,6})\\s+(\\S.*?)\\s*$");

    private static final String MARKDOWN = ".md";
    private static final String ASCIIDOC = ".adoc";
    private static final List<String> DOC_EXTENSIONS = List.of(MARKDOWN, ASCIIDOC);
    private static final Set<String> LICENCE_FILES = Set.of("LICENSE" + MARKDOWN, "NOTICE" + MARKDOWN);

    private Chunker() {}

    static List<Document> load(Path corpus) throws IOException {
        List<Document> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(corpus)) {
            List<Path> sorted = files.filter(Files::isRegularFile)
                    .filter(Chunker::isDocFile)
                    .filter(f -> !isLicenceFile(corpus, f)).sorted().toList();
            for (Path p : sorted) {
                chunkFile(Files.readString(p), corpus.relativize(p).toString().replace('\\', '/'), out);
            }
        }
        return out;
    }

    private static boolean isDocFile(Path file) {
        return DOC_EXTENSIONS.stream().anyMatch(file.toString()::endsWith);
    }

    private static String withoutExtension(String fileName) {
        return DOC_EXTENSIONS.stream().filter(fileName::endsWith).findFirst()
                .map(ext -> fileName.substring(0, fileName.length() - ext.length()))
                .orElse(fileName);
    }

    private static boolean isLicenceFile(Path corpus, Path file) {
        return file.getParent().equals(corpus) && LICENCE_FILES.contains(file.getFileName().toString());
    }

    private static void chunkFile(String text, String source, List<Document> out) {
        String fileTitle = withoutExtension(source.substring(source.lastIndexOf('/') + 1));
        String docTitle = null;                         // first level-1 heading; else the file name
        StringBuilder body = new StringBuilder();
        List<Integer> markerAt = new ArrayList<>();     // body offset where a heading path takes effect
        List<String> markerPath = new ArrayList<>();    // heading path effective from that offset
        markerAt.add(0);
        markerPath.add("");
        Deque<Integer> levels = new ArrayDeque<>();
        Deque<String> names = new ArrayDeque<>();

        for (String line : text.split("\n", -1)) {
            Matcher m = HEADING.matcher(line);
            if (m.matches()) {
                int level = m.group(1).length();
                String name = m.group(2).trim();
                if (docTitle == null && level == 1) docTitle = name;
                while (!levels.isEmpty() && levels.peekLast() >= level) {
                    levels.removeLast();
                    names.removeLast();
                }
                levels.addLast(level);
                names.addLast(name);
                markerAt.add(body.length());
                markerPath.add(String.join(" > ", names));
            }
            body.append(line).append('\n');
        }
        if (docTitle == null) docTitle = fileTitle;
        windowize(body.toString(), source, docTitle, markerAt, markerPath, out);
    }

    private static void windowize(String body, String source, String docTitle,
                                  List<Integer> markerAt, List<String> markerPath, List<Document> out) {
        if (body.isBlank()) return;
        for (int start = 0; start < body.length(); start += (SIZE - OVERLAP)) {
            int end = Math.min(start + SIZE, body.length());
            String piece = body.substring(start, end);
            if (piece.isBlank()) { if (end == body.length()) break; else continue; }

            // Every heading path this window covers: the one active at its start, plus any that begin inside it.
            LinkedHashSet<String> headings = new LinkedHashSet<>();
            String active = pathAt(start, markerAt, markerPath);
            if (!active.isEmpty()) headings.add(active);
            for (int i = 0; i < markerAt.size(); i++) {
                if (markerAt.get(i) >= start && markerAt.get(i) < end && !markerPath.get(i).isEmpty()) {
                    headings.add(markerPath.get(i));
                }
            }
            String headingContext = headings.isEmpty() ? docTitle : docTitle + " > " + String.join(" | ", headings);
            String embedded = headingContext + "\n\n" + piece.strip();   // title + heading path(s) THEN body
            out.add(Document.builder().text(embedded)
                    .metadata(Map.of("source", source, "heading", headingContext, "title", docTitle)).build());
            if (end == body.length()) break;
        }
    }

    private static String pathAt(int offset, List<Integer> markerAt, List<String> markerPath) {
        String path = "";
        for (int i = 0; i < markerAt.size(); i++) {
            if (markerAt.get(i) <= offset) path = markerPath.get(i);
            else break;
        }
        return path;
    }
}
