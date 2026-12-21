package com.example.rag.retrieval;

import com.example.rag.model.ChunkMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.document.Document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ChunkerTest {

    @Test
    void skipsTheCorpusLicenceAndNoticeButKeepsDocs(@TempDir Path corpus) throws IOException {
        Files.writeString(corpus.resolve("LICENSE.md"), "# Licence\nterms");
        Files.writeString(corpus.resolve("NOTICE.md"), "# Notice\nsource");
        Files.writeString(corpus.resolve("README.md"), "# Readme\nbuild with gradle");
        Files.createDirectories(corpus.resolve("docs"));
        Files.writeString(corpus.resolve("docs/guide.adoc"), "= Guide\nwrite tests");

        assertThat(Chunker.load(corpus))
                .extracting(d -> (String) d.getMetadata().get(ChunkMetadata.SOURCE))
                .containsExactlyInAnyOrder("README.md", "docs/guide.adoc");
    }

    @Test
    void recordsTheHeadingPathForCitations(@TempDir Path corpus) throws IOException {
        Files.writeString(corpus.resolve("README.md"), "# Readme\n## Building from Source\nrun ./gradlew build");

        Document chunk = Chunker.load(corpus).getFirst();

        assertThat((String) chunk.getMetadata().get(ChunkMetadata.HEADING)).contains("Building from Source");
    }
}
