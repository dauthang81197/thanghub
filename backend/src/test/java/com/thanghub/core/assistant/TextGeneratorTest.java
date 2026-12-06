package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TextGeneratorTest {
    private final FakeClaude fake = new FakeClaude();

    private TextGenerator generator(String key) {
        return new TextGenerator(new ClaudeClient(key, "claude-sonnet-5-5", fake.url(), Duration.ofSeconds(5)));
    }

    @AfterEach
    void stop() {
        fake.reset();
    }

    @Test
    void returnsTheTextOfTheAnswerAndSendsTheQuestion() {
        fake.says("[\"a\"]");
        assertThat(generator("k").generate("system", "hỏi gì đó")).isEqualTo("[\"a\"]");
        assertThat(fake.sent).hasSize(1);
        assertThat(fake.sent.getFirst()).contains("hỏi gì đó");
    }

    @Test
    void withoutAKeyItIsUnavailableAndAsksNothing() {
        assertThatThrownBy(() -> generator("").generate("s", "u")).isInstanceOf(TextGenerator.Unavailable.class);
        assertThat(fake.sent).isEmpty();
    }

    @Test
    void aFailingServiceOrACutOffAnswerIsUnavailable() {
        fake.fails(500);
        assertThatThrownBy(() -> generator("k").generate("s", "u")).isInstanceOf(TextGenerator.Unavailable.class);
        fake.stops("max_tokens");
        assertThatThrownBy(() -> generator("k").generate("s", "u")).isInstanceOf(TextGenerator.Unavailable.class);
    }
}
