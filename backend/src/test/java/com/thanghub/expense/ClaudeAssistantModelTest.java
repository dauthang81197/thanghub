package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The real client against a local stand-in for the API: what is sent, and how each outcome is read. */
class ClaudeAssistantModelTest {
    private final AtomicReference<String> sent = new AtomicReference<>();
    private final AtomicReference<String> beta = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String response;
    private volatile long delayMs;
    private HttpServer server;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            sent.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            beta.set(exchange.getRequestHeaders().getFirst("anthropic-beta"));
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.getResponseHeaders().add("retry-after-ms", "1");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ClaudeAssistantModel model(String id, Duration timeout) {
        return new ClaudeAssistantModel("test-key", id, "http://127.0.0.1:" + server.getAddress().getPort(), timeout);
    }

    private static String message(String stopReason, String text) {
        String content = text == null ? "[]" : "[{\"type\":\"text\",\"text\":\"" + text.replace("\"", "\\\"") + "\"}]";
        return "{\"id\":\"msg_1\",\"type\":\"message\",\"role\":\"assistant\",\"model\":\"claude-sonnet-5-5\",\"content\":"
                + content + ",\"stop_reason\":\"" + stopReason + "\",\"usage\":{\"input_tokens\":1,\"output_tokens\":1}}";
    }

    private static AssistantModel.Request request(AssistantModel.Picture picture) {
        return new AssistantModel.Request("ăn phở 45k", picture, LocalDate.of(2026, 12, 4), List.of("Ăn uống"));
    }

    @Test
    void sendsPictureTextSchemaAndFallbackAndReadsTheAnswer() {
        response = message("end_turn", "{\"reply\":\"\",\"entries\":[{\"kind\":\"expense\",\"amount\":\"45000\","
                + "\"date\":\"\",\"category\":\"Ăn uống\",\"note\":\"phở\"}]}");
        AssistantModel.Answer answer = model("claude-sonnet-5-5", Duration.ofSeconds(5))
                .read(request(new AssistantModel.Picture("image/jpeg", new byte[] {1, 2, 3})));
        assertThat(answer.entries()).containsExactly(
                new AssistantModel.Proposal("expense", "45000", "", "Ăn uống", "phở"));
        assertThat(sent.get())
                .contains("\"model\":\"claude-sonnet-5-5\"", "\"effort\":\"low\"", "\"fallbacks\":\"default\"",
                        "\"media_type\":\"image/jpeg\"", "\"data\":\"AQID\"", "json_schema", "ăn phở 45k", "2026-12-04");
        assertThat(beta.get()).contains("server-side-fallback-2026-07-01");
    }

    @Test
    void aModelWithoutServerFallbackIsNotSentOne() {
        response = message("end_turn", "{\"reply\":\"hỏi lại\",\"entries\":[]}");
        model("claude-haiku-5-5", Duration.ofSeconds(5)).read(request(null));
        assertThat(sent.get()).doesNotContain("fallbacks");
    }

    @Test
    void refusalCutOffGarbageAndServerErrorAreUnavailable() {
        ClaudeAssistantModel model = model("claude-sonnet-5-5", Duration.ofSeconds(5));
        for (String body : List.of(message("refusal", null), message("max_tokens", "{\"reply\""),
                message("end_turn", "không phải JSON"), message("end_turn", null))) {
            response = body;
            assertThatThrownBy(() -> model.read(request(null))).isInstanceOf(AssistantModel.Unavailable.class);
        }
        status = 500;
        response = "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"boom\"}}";
        assertThatThrownBy(() -> model.read(request(null))).isInstanceOf(AssistantModel.Unavailable.class);
    }

    @Test
    void aSlowAnswerIsUnavailable() {
        response = message("end_turn", "{\"reply\":\"\",\"entries\":[]}");
        delayMs = 600;
        assertThatThrownBy(() -> model("claude-sonnet-5-5", Duration.ofMillis(100)).read(request(null)))
                .isInstanceOf(AssistantModel.Unavailable.class);
    }

    @Test
    void withoutAKeyItIsNotConfigured() {
        assertThat(new ClaudeAssistantModel("", "claude-sonnet-5-5", "http://localhost", Duration.ofSeconds(1))
                .configured()).isFalse();
    }
}
