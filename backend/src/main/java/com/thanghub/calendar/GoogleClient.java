package com.thanghub.calendar;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** The few calls made to Google: the consent page, the two token exchanges, and writing one event. */
@Component
class GoogleClient {
    static final String SCOPE = "https://www.googleapis.com/auth/calendar.events";

    /** Google no longer accepts the refresh token: the owner has to connect again. */
    static class Revoked extends RuntimeException {}

    private final String clientId;
    private final String clientSecret;
    private final String authUrl;
    private final String tokenUrl;
    private final String eventsUrl;
    private final RestClient http;

    GoogleClient(
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.google.client-secret}") String clientSecret,
            @Value("${app.google-calendar.auth-url:https://accounts.google.com/o/oauth2/v2/auth}") String authUrl,
            @Value("${app.google-calendar.token-url:https://oauth2.googleapis.com/token}") String tokenUrl,
            @Value("${app.google-calendar.api-url:https://www.googleapis.com/calendar/v3}") String apiUrl) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.authUrl = authUrl;
        this.tokenUrl = tokenUrl;
        this.eventsUrl = apiUrl + "/calendars/primary/events";
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    boolean configured() {
        return !clientId.isBlank() && !"not-configured".equals(clientId);
    }

    /** {@code prompt=consent} makes Google hand out a refresh token every time, not only the first. */
    String consentUrl(String state, String redirectUri) {
        return authUrl + "?response_type=code&access_type=offline&prompt=consent&client_id=" + encode(clientId)
                + "&redirect_uri=" + encode(redirectUri) + "&scope=" + encode(SCOPE) + "&state=" + encode(state);
    }

    /** The refresh token for a consent code, or null when Google granted no calendar access. */
    String exchange(String code, String redirectUri) {
        MultiValueMap<String, String> form = form("authorization_code");
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        JsonNode answer = token(form);
        boolean granted = answer.path("scope").asText("").contains(SCOPE);
        String refresh = answer.path("refresh_token").asText("");
        return granted && !refresh.isEmpty() ? refresh : null;
    }

    String accessToken(String refreshToken) {
        MultiValueMap<String, String> form = form("refresh_token");
        form.add("refresh_token", refreshToken);
        try {
            return token(form).path("access_token").asText();
        } catch (HttpClientErrorException.BadRequest e) {
            if (e.getResponseBodyAsString().contains("invalid_grant")) {
                throw new Revoked();
            }
            throw e;
        }
    }

    /** Creates the event under our own id, or overwrites it when it is already there. */
    void put(String accessToken, String id, Map<String, Object> event) {
        try {
            http.post().uri(eventsUrl).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON).body(event).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            http.put().uri(eventsUrl + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON).body(event).retrieve().toBodilessEntity();
        }
    }

    /** Already gone counts as deleted. */
    void delete(String accessToken, String id) {
        try {
            http.delete().uri(eventsUrl + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound | HttpClientErrorException.Gone e) {
            // nothing to do
        }
    }

    private MultiValueMap<String, String> form(String grantType) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", grantType);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        return form;
    }

    private JsonNode token(MultiValueMap<String, String> form) {
        return http.post().uri(tokenUrl).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(JsonNode.class);
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
