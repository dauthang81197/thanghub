package com.thanghub.core.privacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.web.ErrorResponseException;

/** The code here is made up for the test. */
class PrivacyControllerTest {
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-04T00:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };

    private static int status(PrivacyController privacy, String pin) {
        try {
            privacy.unlock(new PrivacyController.Unlock(pin));
            return 204;
        } catch (ErrorResponseException e) {
            return e.getStatusCode().value();
        }
    }

    @Test
    void onlyTheConfiguredCodeOpensAndFiveWrongOnesMakeEveryoneWait() {
        var privacy = new PrivacyController("424242", clock);
        assertThat(status(privacy, "424242")).isEqualTo(204);
        for (int i = 0; i < 4; i++) {
            assertThat(status(privacy, "000000")).isEqualTo(400);
        }
        assertThat(status(privacy, null)).isEqualTo(429);
        assertThat(status(privacy, "424242")).isEqualTo(429);

        now.set(now.get().plus(Duration.ofMinutes(5)).plusSeconds(1));
        assertThat(status(privacy, "424242")).isEqualTo(204);
    }

    @Test
    void aRightCodeStartsTheCountAgain() {
        var privacy = new PrivacyController("424242", clock);
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                assertThat(status(privacy, "1")).isEqualTo(400);
            }
            assertThat(status(privacy, "424242")).isEqualTo(204);
        }
    }

    @Test
    void withoutACodeNothingOpens() {
        var privacy = new PrivacyController("  ", clock);
        assertThat(status(privacy, "")).isEqualTo(503);
        assertThatThrownBy(() -> privacy.unlock(new PrivacyController.Unlock("  ")))
                .hasMessageContaining("EXPENSE_PIN");
    }
}
