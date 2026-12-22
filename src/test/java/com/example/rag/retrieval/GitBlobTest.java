package com.example.rag.retrieval;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class GitBlobTest {

    @Test
    void matchesGitHashObjectForText() {
        assertThat(GitBlob.sha("hello\n")).isEqualTo("ce013625030ba8dba906f756967f9e9ca394464a");
    }

    @Test
    void matchesGitHashObjectForACorpusFile() throws IOException {
        assertThat(GitBlob.sha(Files.readAllBytes(Path.of("corpus/README.md"))))
                .isEqualTo("b6b7d6910396c8dd6ddf04d1ff2f5f5f0e686265");
    }
}
