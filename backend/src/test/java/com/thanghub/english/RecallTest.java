package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RecallTest {
    @Test
    void forgivesEverythingButTheSpelling() {
        assertThat(Recall.matches("Look forward to", "  look   forward TO ")).isTrue();
        assertThat(Recall.matches("to run (v)", "run")).isTrue();
        assertThat(Recall.matches("don’t", "don't!")).isTrue();
        assertThat(Recall.matches("tomorrow", "morrow")).isFalse();
        assertThat(Recall.matches("receive", "recieve")).isFalse();
        assertThat(Recall.matches("run", "")).isFalse();
    }
}
