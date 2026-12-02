package com.thanghub.core.auth;

import com.thanghub.core.AppProperties;
import com.thanghub.core.common.UuidV7;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Login sessions backed by refresh tokens. Revoking a session also invalidates its access tokens. */
@Service
public class SessionService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final AppProperties props;
    private final Clock clock;

    public SessionService(RefreshTokenRepository tokens, AppProperties props, Clock clock) {
        this.tokens = tokens;
        this.props = props;
        this.clock = clock;
    }

    /** A new session and the raw refresh token to hand to the browser (the only time it is visible). */
    public record Started(RefreshToken session, String rawToken) {}

    @Transactional
    public Started start(UUID userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken session = new RefreshToken(
                UuidV7.next(), userId, hash(raw), Instant.now(clock).plus(props.refresh().ttl()));
        return new Started(tokens.save(session), raw);
    }

    @Transactional(readOnly = true)
    public Optional<RefreshToken> findActive(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(hash(rawToken)).filter(t -> t.isActive(Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public boolean isActive(UUID sessionId) {
        return tokens.findById(sessionId).filter(t -> t.isActive(Instant.now(clock))).isPresent();
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        tokens.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
