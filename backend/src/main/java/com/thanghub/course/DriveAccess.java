package com.thanghub.course;

import com.fasterxml.jackson.databind.JsonNode;
import com.thanghub.core.AppProperties;
import com.thanghub.core.web.ApiProblem;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * The owner's read-only link to Google Drive, made once: the refresh token is kept encrypted, and a part's video is
 * played by fetching it from Drive here and passing it on, so the learner's browser needs no Google session. A
 * {@code <video>} cannot send the session token, so the page gets a short-lived signed link to the stream.
 */
@Service
class DriveAccess {
    private static final Logger LOG = LoggerFactory.getLogger(DriveAccess.class);

    static final String SCOPE = "https://www.googleapis.com/auth/drive.readonly";
    static final Duration LINK_LIFETIME = Duration.ofHours(6);
    private static final String DEFAULT_RETURN = "/courses";

    record Status(boolean configured, boolean connected, boolean broken) {}

    /** Google no longer accepts the refresh token: the owner has to connect again. */
    private static class Revoked extends RuntimeException {}

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final String clientId;
    private final String clientSecret;
    private final String authUrl;
    private final String tokenUrl;
    private final String apiUrl;
    private final String redirectUri;
    private final String frontendUrl;
    private final SecretKeySpec key;
    private final byte[] signingKey;
    private final RestClient http;
    private final HttpClient stream = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final SecureRandom random = new SecureRandom();
    private String cachedAccess;
    private Instant cachedUntil = Instant.EPOCH;

    DriveAccess(JdbcTemplate jdbc, Clock clock, AppProperties app,
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret,
            @Value("${app.google-drive.auth-url:https://accounts.google.com/o/oauth2/v2/auth}") String authUrl,
            @Value("${app.google-drive.token-url:https://oauth2.googleapis.com/token}") String tokenUrl,
            @Value("${app.google-drive.api-url:https://www.googleapis.com/drive/v3}") String apiUrl) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.authUrl = authUrl;
        this.tokenUrl = tokenUrl;
        this.apiUrl = apiUrl;
        this.frontendUrl = app.frontendUrl();
        this.redirectUri = frontendUrl + "/api/v1/course/drive/callback";
        this.key = new SecretKeySpec(sha256("google-drive:" + app.jwt().secret()), "AES");
        this.signingKey = sha256("drive-stream:" + app.jwt().secret());
        this.http = RestClient.builder().build();
    }

    boolean configured() {
        return !clientId.isBlank() && !"not-configured".equals(clientId);
    }

    Status status() {
        List<Boolean> broken = jdbc.queryForList("select broken from crs_drive_account", Boolean.class);
        boolean connected = !broken.isEmpty();
        return new Status(configured(), connected && !broken.get(0), connected && broken.get(0));
    }

    boolean connected() {
        return status().connected();
    }

    /** The Google page where the owner grants access; Google sends the browser back to {@code returnTo} after. */
    String begin(String returnTo) {
        if (!configured()) {
            throw ApiProblem.conflict("google", "Chưa cấu hình GOOGLE_CLIENT_ID và GOOGLE_CLIENT_SECRET");
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        jdbc.update("delete from crs_drive_state where expires_at < ?", now());
        jdbc.update("insert into crs_drive_state (state, expires_at, return_to) values (?, ?, ?)", state,
                Timestamp.from(Instant.now(clock).plus(10, ChronoUnit.MINUTES)), safeReturn(returnTo));
        return authUrl + "?response_type=code&access_type=offline&prompt=consent&client_id=" + encode(clientId)
                + "&redirect_uri=" + encode(redirectUri) + "&scope=" + encode(SCOPE) + "&state=" + encode(state);
    }

    /** Google's redirect: where in the app to send the browser, with the outcome appended. */
    String finish(String code, String state) {
        List<String> back = state == null ? List.of() : jdbc.queryForList(
                "delete from crs_drive_state where state = ? and expires_at >= ? returning return_to", String.class,
                state, now());
        if (back.isEmpty()) {
            return frontendUrl + DEFAULT_RETURN + "?drive=failed";
        }
        String outcome = "failed";
        if (code != null) {
            try {
                MultiValueMap<String, String> form = form("authorization_code");
                form.add("code", code);
                form.add("redirect_uri", redirectUri);
                JsonNode answer = token(form);
                String refresh = answer.path("refresh_token").asText("");
                if (answer.path("scope").asText("").contains(SCOPE) && !refresh.isEmpty()) {
                    jdbc.update("insert into crs_drive_account (id, refresh_token, broken, connected_at)"
                            + " values (1, ?, false, ?) on conflict (id) do update set refresh_token ="
                            + " excluded.refresh_token, broken = false, connected_at = excluded.connected_at",
                            encrypt(refresh), now());
                    forget();
                    outcome = "connected";
                }
            } catch (RuntimeException e) {
                LOG.warn("Google Drive connect failed: {}", e.getClass().getSimpleName());
            }
        }
        String to = back.get(0);
        return frontendUrl + to + (to.contains("?") ? "&" : "?") + "drive=" + outcome;
    }

    void disconnect() {
        jdbc.update("delete from crs_drive_account");
        forget();
    }

    // ---- signed stream links

    String streamPath(String driveId) {
        return link("stream", driveId);
    }

    /** The same, for a PDF the browser shows in its own viewer. */
    String pdfPath(String driveId) {
        return link("pdf", driveId);
    }

    private String link(String kind, String driveId) {
        long expires = Instant.now(clock).plus(LINK_LIFETIME).getEpochSecond();
        return "/api/v1/course/drive/" + kind + "/" + driveId + "?exp=" + expires + "&sig="
                + sign(kind + ":" + driveId, expires);
    }

    boolean valid(String kind, String driveId, long expires, String sig) {
        return expires >= Instant.now(clock).getEpochSecond() && sig != null
                && MessageDigest.isEqual(sign(kind + ":" + driveId, expires).getBytes(StandardCharsets.UTF_8),
                        sig.getBytes(StandardCharsets.UTF_8));
    }

    // ---- the video itself

    /** Passes the file on, with Range so the player can seek. Writes the status itself, never throws to the caller. */
    void play(String driveId, String range, boolean pdf, HttpServletResponse out) throws IOException {
        String access;
        try {
            access = accessToken();
        } catch (IllegalStateException | Revoked e) {
            refuse(out, HttpServletResponse.SC_FORBIDDEN, e instanceof Revoked ? "token:invalid_grant" : "not-connected");
            return;
        } catch (HttpClientErrorException e) {
            refuse(out, HttpServletResponse.SC_BAD_GATEWAY, "token:" + reason(e.getResponseBodyAsString()));
            return;
        } catch (RuntimeException e) {
            refuse(out, HttpServletResponse.SC_BAD_GATEWAY, "token:" + e.getClass().getSimpleName());
            return;
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create(apiUrl + "/files/" + encode(driveId) + "?alt=media&supportsAllDrives=true"))
                .header("Authorization", "Bearer " + access).timeout(Duration.ofSeconds(30));
        if (range != null && range.matches("bytes=\\d*-\\d*")) {
            request.header("Range", range);
        }
        HttpResponse<InputStream> answer;
        try {
            answer = stream.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            refuse(out, HttpServletResponse.SC_BAD_GATEWAY, "io:interrupted");
            return;
        } catch (IOException e) {
            refuse(out, HttpServletResponse.SC_BAD_GATEWAY, "io:" + e.getClass().getSimpleName());
            return;
        }
        try (InputStream in = answer.body()) {
            int code = answer.statusCode();
            if (code != 200 && code != 206) {
                String why = "drive:" + code + ":" + reason(new String(in.readNBytes(4096), StandardCharsets.UTF_8));
                refuse(out, code == 404 ? 404 : code == 401 || code == 403 ? 403 : 502, why);
                return;
            }
            out.setStatus(code);
            String type = answer.headers().firstValue("Content-Type").orElse("");
            if (pdf) {
                out.setContentType("application/pdf");
                out.setHeader("Content-Disposition", "inline");
            } else {
                out.setContentType(type.isEmpty() || type.startsWith("application/octet-stream") ? "video/mp4" : type);
            }
            answer.headers().firstValue("Content-Length").ifPresent(v -> out.setHeader("Content-Length", v));
            answer.headers().firstValue("Content-Range").ifPresent(v -> out.setHeader("Content-Range", v));
            out.setHeader("Accept-Ranges", "bytes");
            out.setHeader("Cache-Control", "private, max-age=3600");
            try {
                in.transferTo(out.getOutputStream());
            } catch (IOException e) {
                // the player closed the connection, as it does when it seeks
            }
        }
    }

    /**
     * Says no with Google's own word for why (an error code such as {@code accessNotConfigured}, never file content),
     * so the page can tell the owner what to fix; it is logged too.
     */
    private static void refuse(HttpServletResponse out, int status, String why) throws IOException {
        LOG.warn("Drive stream refused: {}", why);
        out.setStatus(status);
        out.setContentType("text/plain;charset=UTF-8");
        out.getWriter().write(why);
    }

    /** The short error code in a Google error body, or "unknown". */
    private static String reason(String body) {
        try {
            JsonNode json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body);
            JsonNode error = json.path("error");
            String code = error.isTextual() ? error.asText() : error.path("errors").path(0).path("reason").asText(
                    error.path("status").asText(""));
            String clean = code.replaceAll("[^A-Za-z0-9_.-]", "");
            return clean.isEmpty() ? "unknown" : clean.substring(0, Math.min(60, clean.length()));
        } catch (IOException | RuntimeException e) {
            return "unknown";
        }
    }

    /** The whole file, for a PDF handed to the model; null when it is larger than {@code max} bytes. */
    byte[] fetch(String driveId, long max) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create(apiUrl + "/files/" + encode(driveId) + "?alt=media&supportsAllDrives=true"))
                .header("Authorization", "Bearer " + accessToken()).timeout(Duration.ofSeconds(60)).build();
        try {
            HttpResponse<InputStream> answer = stream.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = answer.body()) {
                if (answer.statusCode() != 200) {
                    throw new IOException("Drive answered " + answer.statusCode());
                }
                byte[] bytes = in.readNBytes((int) max + 1);
                return bytes.length > max ? null : bytes;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    private synchronized String accessToken() {
        if (cachedAccess != null && Instant.now(clock).isBefore(cachedUntil)) {
            return cachedAccess;
        }
        List<String> stored = jdbc.queryForList("select refresh_token from crs_drive_account where not broken",
                String.class);
        if (stored.isEmpty()) {
            throw new IllegalStateException("not connected");
        }
        MultiValueMap<String, String> form = form("refresh_token");
        form.add("refresh_token", decrypt(stored.get(0)));
        try {
            JsonNode answer = token(form);
            cachedAccess = answer.path("access_token").asText();
            cachedUntil = Instant.now(clock).plusSeconds(Math.max(60, answer.path("expires_in").asLong(3600) - 300));
            return cachedAccess;
        } catch (HttpClientErrorException.BadRequest e) {
            if (e.getResponseBodyAsString().contains("invalid_grant")) {
                jdbc.update("update crs_drive_account set broken = true");
                forget();
                throw new Revoked();
            }
            throw e;
        }
    }

    private synchronized void forget() {
        cachedAccess = null;
        cachedUntil = Instant.EPOCH;
    }

    private MultiValueMap<String, String> form(String grantType) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", grantType);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        return form;
    }

    private JsonNode token(MultiValueMap<String, String> form) {
        return http.post().uri(tokenUrl).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
                .body(JsonNode.class);
    }

    /** Only a path inside this app; anything else would let the redirect leave it. */
    private static String safeReturn(String to) {
        return to != null && to.startsWith("/") && !to.startsWith("//") && !to.contains("\\") && to.length() <= 300
                && to.chars().allMatch(c -> c >= 0x20 && c < 0x7f) ? to : DEFAULT_RETURN;
    }

    private Timestamp now() {
        return Timestamp.from(Instant.now(clock));
    }

    private String sign(String driveId, long expires) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal((driveId + "." + expires).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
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

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
