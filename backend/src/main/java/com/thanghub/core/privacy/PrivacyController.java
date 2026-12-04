package com.thanghub.core.privacy;

import com.thanghub.core.web.ApiProblem;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Says whether a code opens the figures the app keeps covered from onlookers. It guards the screen only: the other
 * endpoints answer the signed-in owner with or without it. The code comes from configuration, never from the
 * repository.
 */
@RestController
@RequestMapping("/api/v1/privacy")
class PrivacyController {
    static final int TRIES = 5;
    static final Duration WAIT = Duration.ofMinutes(5);

    record Unlock(String pin) {}

    private final byte[] pin;
    private final Clock clock;
    // One owner, one counter; a restart forgets it.
    private int wrong;
    private Instant blockedUntil = Instant.EPOCH;

    PrivacyController(@Value("${app.privacy.pin:}") String pin, Clock clock) {
        this.pin = pin.strip().getBytes(StandardCharsets.UTF_8);
        this.clock = clock;
    }

    @PostMapping("/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    synchronized void unlock(@RequestBody Unlock body) {
        if (pin.length == 0) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "Máy chủ chưa cấu hình mã PIN (EXPENSE_PIN)");
        }
        Instant now = Instant.now(clock);
        if (now.isBefore(blockedUntil)) {
            throw blocked();
        }
        byte[] given = body.pin() == null ? new byte[0] : body.pin().getBytes(StandardCharsets.UTF_8);
        if (MessageDigest.isEqual(pin, given)) {
            wrong = 0;
            return;
        }
        if (++wrong >= TRIES) {
            wrong = 0;
            blockedUntil = now.plus(WAIT);
            throw blocked();
        }
        throw ApiProblem.badRequest("pin", "Mã PIN không đúng");
    }

    private static RuntimeException blocked() {
        return ApiProblem.of(HttpStatus.TOO_MANY_REQUESTS,
                "Nhập sai " + TRIES + " lần, hãy đợi " + WAIT.toMinutes() + " phút");
    }
}
