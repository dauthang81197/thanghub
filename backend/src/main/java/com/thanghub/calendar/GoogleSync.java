package com.thanghub.calendar;

import com.thanghub.core.AppProperties;
import com.thanghub.core.web.ApiProblem;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Keeps the owner's Google Calendar like this one, one way only. Each run compares the events here with what
 * was last sent, so it does not matter who changed an event, and a send that failed is simply tried again.
 */
@Service
class GoogleSync {
    private static final Logger LOG = LoggerFactory.getLogger(GoogleSync.class);

    /** Events here have no end; Google needs one. */
    static final long DURATION_MINUTES = 60;

    record Status(boolean configured, boolean connected, boolean broken, int waiting) {}

    private final CalendarEventRepository events;
    private final GoogleClient google;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final String redirectUri;
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    GoogleSync(CalendarEventRepository events, GoogleClient google, JdbcTemplate jdbc, Clock clock, AppProperties app) {
        this.events = events;
        this.google = google;
        this.jdbc = jdbc;
        this.clock = clock;
        this.redirectUri = app.frontendUrl() + "/api/v1/calendar/google/callback";
        this.key = new SecretKeySpec(sha256("google-calendar:" + app.jwt().secret()), "AES");
    }

    Status status() {
        List<Boolean> broken = jdbc.queryForList("select broken from cal_google_account", Boolean.class);
        boolean connected = !broken.isEmpty();
        return new Status(google.configured(), connected, connected && broken.get(0), connected ? waiting().size() : 0);
    }

    /** The Google page where the owner grants access. */
    String begin() {
        if (!google.configured()) {
            throw ApiProblem.conflict("google", "Chưa cấu hình GOOGLE_CLIENT_ID và GOOGLE_CLIENT_SECRET");
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        jdbc.update("delete from cal_google_state where expires_at < ?", now());
        jdbc.update("insert into cal_google_state (state, expires_at) values (?, ?)", state,
                Timestamp.from(Instant.now(clock).plus(10, ChronoUnit.MINUTES)));
        return google.consentUrl(state, redirectUri);
    }

    /** Google's redirect. True when the connection was saved. */
    boolean finish(String code, String state) {
        if (state == null || jdbc.update("delete from cal_google_state where state = ? and expires_at >= ?", state, now()) != 1
                || code == null) {
            return false;
        }
        try {
            String refresh = google.exchange(code, redirectUri);
            if (refresh == null) {
                return false;
            }
            jdbc.update("insert into cal_google_account (id, refresh_token, broken, connected_at) values (1, ?, false, ?)"
                    + " on conflict (id) do update set refresh_token = excluded.refresh_token, broken = false,"
                    + " connected_at = excluded.connected_at", encrypt(refresh), now());
            // possibly another account than before: send everything again
            jdbc.update("update cal_google_link set pushed_hash = ''");
            return true;
        } catch (RuntimeException e) {
            LOG.warn("Google Calendar connect failed: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    /** Stops sending. What is already in Google stays there. */
    void disconnect() {
        jdbc.update("delete from cal_google_account");
    }

    @Scheduled(fixedDelayString = "${app.google-calendar.scan-ms:15000}", initialDelayString = "${app.google-calendar.scan-ms:15000}")
    synchronized void sync() {
        List<String> token = jdbc.queryForList("select refresh_token from cal_google_account where not broken", String.class);
        if (token.isEmpty()) {
            return;
        }
        List<Change> changes = waiting();
        if (changes.isEmpty()) {
            return;
        }
        String access;
        try {
            access = google.accessToken(decrypt(token.get(0)));
        } catch (GoogleClient.Revoked | IllegalStateException e) {
            jdbc.update("update cal_google_account set broken = true");
            return;
        } catch (RuntimeException e) {
            LOG.warn("Google Calendar not reached: {}", e.getClass().getSimpleName());
            return;
        }
        for (Change change : changes) {
            try {
                if (change.body() == null) {
                    google.delete(access, googleId(change.eventId()));
                    jdbc.update("delete from cal_google_link where event_id = ?", change.eventId());
                } else {
                    google.put(access, googleId(change.eventId()), change.body());
                    jdbc.update("insert into cal_google_link (event_id, pushed_hash) values (?, ?)"
                            + " on conflict (event_id) do update set pushed_hash = excluded.pushed_hash",
                            change.eventId(), change.hash());
                }
            } catch (RuntimeException e) {
                // left as it was, so the next run tries again
                LOG.warn("Google Calendar change not sent: {}", e.getClass().getSimpleName());
            }
        }
    }

    /** A null body means the event is gone here and has to go there. */
    private record Change(UUID eventId, Map<String, Object> body, String hash) {}

    private List<Change> waiting() {
        Map<UUID, String> sent = new HashMap<>();
        jdbc.query("select event_id, pushed_hash from cal_google_link",
                rs -> {
                    sent.put(rs.getObject(1, UUID.class), rs.getString(2));
                });
        Instant now = Instant.now(clock);
        List<Change> changes = new java.util.ArrayList<>();
        for (CalendarEvent event : events.findAll()) {
            boolean known = sent.containsKey(event.getId());
            String pushed = sent.remove(event.getId());
            // a one-off already over that Google never had is history, not something to put in a calendar
            if (!known && Recurrence.NONE.equals(event.getRepeat()) && event.getStartsAt().isBefore(now)) {
                continue;
            }
            Map<String, Object> body = body(event);
            String hash = HexFormat.of().formatHex(sha256(body.toString()));
            if (!hash.equals(pushed)) {
                changes.add(new Change(event.getId(), body, hash));
            }
        }
        sent.keySet().forEach(id -> changes.add(new Change(id, null, null)));
        return changes;
    }

    /** Google accepts our own ids made of 0-9 and a-v, which a UUID without dashes is. */
    static String googleId(UUID id) {
        return id.toString().replace("-", "");
    }

    static Map<String, Object> body(CalendarEvent event) {
        ZonedDateTime start = event.getStartsAt().atZone(CalendarService.LOCAL_ZONE);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", googleId(event.getId()));
        body.put("status", "confirmed");
        body.put("summary", event.getTitle());
        body.put("description", event.getNote() == null ? "" : event.getNote());
        body.put("start", moment(start));
        body.put("end", moment(start.plusMinutes(DURATION_MINUTES)));
        body.put("reminders", Map.of("useDefault", false,
                "overrides", List.of(Map.of("method", "popup", "minutes", event.getLeadMinutes()))));
        String rule = rule(event.getRepeat(), start.getDayOfMonth());
        if (rule != null) {
            body.put("recurrence", List.of(rule));
        }
        return body;
    }

    private static Map<String, String> moment(ZonedDateTime at) {
        Map<String, String> moment = new LinkedHashMap<>();
        moment.put("dateTime", at.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        moment.put("timeZone", CalendarService.LOCAL_ZONE.getId());
        return moment;
    }

    static String rule(String repeat, int dayOfMonth) {
        return switch (repeat) {
            case "daily" -> "RRULE:FREQ=DAILY";
            case "weekly" -> "RRULE:FREQ=WEEKLY";
            // here a series on the 31st falls on the last day of a shorter month; Google would skip that month
            case "monthly" -> dayOfMonth <= 28 ? "RRULE:FREQ=MONTHLY"
                    : "RRULE:FREQ=MONTHLY;BYMONTHDAY=" + String.join(",",
                            java.util.stream.IntStream.rangeClosed(28, dayOfMonth).mapToObj(Integer::toString).toList())
                            + ";BYSETPOS=-1";
            default -> null;
        };
    }

    private Timestamp now() {
        return Timestamp.from(Instant.now(clock));
    }

    private String encrypt(String plain) {
        try {
            byte[] iv = new byte[12];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] sealed = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = Arrays.copyOf(iv, iv.length + sealed.length);
            System.arraycopy(sealed, 0, out, iv.length, sealed.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Fails when JWT_SECRET has changed since the token was stored. */
    private String decrypt(String stored) {
        try {
            byte[] bytes = Base64.getDecoder().decode(stored);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, bytes, 0, 12));
            return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] sha256(String s) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
