package com.example.rag.cli;

import com.example.rag.exception.InvalidOptionException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RunModeTest {

    private static DefaultApplicationArguments args(String... args) {
        return new DefaultApplicationArguments(args);
    }

    @Test
    void runsTheFullEvaluationWhenNoOptionIsGiven() {
        assertThat(RunMode.from(args())).isEqualTo(RunMode.EVALUATE);
    }

    @Test
    void picksTheModeForEachOption() {
        assertThat(RunMode.from(args("--ask=How do I run the tests?"))).isEqualTo(RunMode.ASK);
        assertThat(RunMode.from(args("--question=Q2"))).isEqualTo(RunMode.QUESTION);
        assertThat(RunMode.from(args("--retrieve-only=Q2"))).isEqualTo(RunMode.RETRIEVE_ONLY);
        assertThat(RunMode.from(args("--dump-source=README.md"))).isEqualTo(RunMode.DUMP_SOURCE);
        assertThat(RunMode.from(args("--compare-retrieval"))).isEqualTo(RunMode.COMPARE_RETRIEVAL);
    }

    @Test
    void readsTheOptionValue() {
        assertThat(RunMode.QUESTION.value(args("--question= Q2 "))).isEqualTo("Q2");
    }

    @Test
    void onlyModesThatCallClaudeNeedAKey() {
        assertThat(RunMode.EVALUATE.needsChatModel()).isTrue();
        assertThat(RunMode.ASK.needsChatModel()).isTrue();
        assertThat(RunMode.QUESTION.needsChatModel()).isTrue();
        assertThat(RunMode.RETRIEVE_ONLY.needsChatModel()).isFalse();
        assertThat(RunMode.DUMP_SOURCE.needsChatModel()).isFalse();
        assertThat(RunMode.COMPARE_RETRIEVAL.needsChatModel()).isFalse();
    }

    @Test
    void keepsTheWholeQuestionForAsk() {
        assertThat(RunMode.ASK.value(args("--ask=How do I register an extension?"))).isEqualTo("How do I register an extension?");
    }

    @Test
    void rejectsTwoModesAtOnce() {
        assertThatThrownBy(() -> RunMode.from(args("--question=Q1", "--compare-retrieval")))
                .isInstanceOf(InvalidOptionException.class).hasMessageContaining("only one");
    }

    @Test
    void rejectsAModeThatIsMissingItsValue() {
        assertThatThrownBy(() -> RunMode.from(args("--question"))).isInstanceOf(InvalidOptionException.class)
                .hasMessageContaining("--question");
    }
}
