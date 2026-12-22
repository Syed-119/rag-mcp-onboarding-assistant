package com.example.rag.retrieval;

import com.example.rag.model.ChunkMetadata;
import org.springframework.ai.document.Document;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

public final class Chunker {

    private static final int CHUNK_CHARS = 3200;
    private static final int OVERLAP_CHARS = 300;
    private static final Pattern HEADING = Pattern.compile("^(#{1,6}|={1,6})\\s+(\\S.*?)\\s*$");

    private static final String MARKDOWN = ".md";
    private static final String ASCIIDOC = ".adoc";
    public static final List<String> DOC_EXTENSIONS = List.of(MARKDOWN, ASCIIDOC);
    private static final Set<String> LICENCE_FILES = Set.of("LICENSE" + MARKDOWN, "NOTICE" + MARKDOWN);

    public static List<Document> load(Path corpus) throws IOException {
        List<Document> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(corpus)) {
            List<Path> sorted = files.filter(Files::isRegularFile)
                    .filter(Chunker::isDocFile)
                    .filter(f -> !isLicenceFile(corpus, f)).sorted().toList();
            for (Path p : sorted) {
                byte[] bytes = Files.readAllBytes(p);
                String source = corpus.relativize(p).toString().replace('\\', '/');
                out.addAll(chunk(new String(bytes, StandardCharsets.UTF_8), source, FileVersion.of(bytes)));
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

    public static List<Document> chunk(String text, String source, String version) {
        List<Document> out = new ArrayList<>();
        String fileTitle = withoutExtension(source.substring(source.lastIndexOf('/') + 1));
        String docTitle = null;
        StringBuilder body = new StringBuilder();
        List<Integer> headingOffsets = new ArrayList<>();
        List<String> headingPaths = new ArrayList<>();
        headingOffsets.add(0);
        headingPaths.add("");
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
                headingOffsets.add(body.length());
                headingPaths.add(String.join(" > ", names));
            }
            body.append(line).append('\n');
        }
        if (docTitle == null) docTitle = fileTitle;
        windowize(body.toString(), source, version, docTitle, headingOffsets, headingPaths, out);
        return out;
    }

    private static void windowize(String body, String source, String version, String docTitle,
                                  List<Integer> headingOffsets, List<String> headingPaths, List<Document> out) {
        if (body.isBlank()) return;
        for (int start = 0; start < body.length(); start += (CHUNK_CHARS - OVERLAP_CHARS)) {
            int end = Math.min(start + CHUNK_CHARS, body.length());
            String piece = body.substring(start, end);
            if (piece.isBlank()) { if (end == body.length()) break; else continue; }

            Set<String> headings = headingsCovered(start, end, headingOffsets, headingPaths);
            String headingContext = headings.isEmpty() ? docTitle : docTitle + " > " + String.join(" | ", headings);
            String textWithHeadings = headingContext + "\n\n" + piece.strip();
            out.add(Document.builder().text(textWithHeadings)
                    .metadata(Map.of(ChunkMetadata.SOURCE, source, ChunkMetadata.HEADING, headingContext, ChunkMetadata.TITLE, docTitle,
                            ChunkMetadata.VERSION, version)).build());
            if (end == body.length()) break;
        }
    }

    private static Set<String> headingsCovered(int start, int end, List<Integer> headingOffsets, List<String> headingPaths) {
        Set<String> headings = new LinkedHashSet<>();
        String activeAtStart = pathAt(start, headingOffsets, headingPaths);
        if (!activeAtStart.isEmpty()) headings.add(activeAtStart);
        for (int i = 0; i < headingOffsets.size(); i++) {
            boolean startsInside = headingOffsets.get(i) >= start && headingOffsets.get(i) < end;
            if (startsInside && !headingPaths.get(i).isEmpty()) {
                headings.add(headingPaths.get(i));
            }
        }
        return headings;
    }

    private static String pathAt(int offset, List<Integer> headingOffsets, List<String> headingPaths) {
        String path = "";
        for (int i = 0; i < headingOffsets.size(); i++) {
            if (headingOffsets.get(i) <= offset) path = headingPaths.get(i);
            else break;
        }
        return path;
    }
}
