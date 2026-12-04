package com.thanghub.core.assistant;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** A local stand-in for the Messages API: plays back scripted answers and keeps what it was sent. */
final class FakeClaude {
    private static final ObjectMapper JSON = new ObjectMapper();

    record Answer(int status, String body) {}

    final List<String> sent = new CopyOnWriteArrayList<>();
    final List<String> betas = new CopyOnWriteArrayList<>();
    private final ConcurrentLinkedDeque<Answer> script = new ConcurrentLinkedDeque<>();
    private final AtomicInteger ids = new AtomicInteger();
    private final HttpServer server;

    FakeClaude() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", exchange -> {
            sent.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            betas.add(String.valueOf(exchange.getRequestHeaders().getFirst("anthropic-beta")));
            Answer answer = script.isEmpty() ? new Answer(500, "{}") : script.poll();
            byte[] body = answer.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("content-type", "application/json");
            exchange.getResponseHeaders().add("retry-after-ms", "1");
            exchange.sendResponseHeaders(answer.status(), body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void reset() {
        sent.clear();
        betas.clear();
        script.clear();
    }

    void says(String text) {
        script.add(new Answer(200, message("end_turn", List.of(Map.of("type", "text", "text", text)))));
    }

    void calls(String tool, Map<String, String> input) {
        script.add(new Answer(200, message("tool_use", List.of(use(tool, input)))));
    }

    void stops(String reason) {
        script.add(new Answer(200, message(reason, List.of())));
    }

    void fails(int status) {
        for (int i = 0; i < 2; i++) { // the client retries once
            script.add(new Answer(status,
                    "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"boom\"}}"));
        }
    }

    private Map<String, Object> use(String tool, Map<String, String> input) {
        return Map.of("type", "tool_use", "id", "toolu_" + ids.incrementAndGet(), "name", tool, "input", input);
    }

    private static String message(String stopReason, List<Map<String, Object>> content) {
        try {
            return JSON.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant",
                    "model", "claude-sonnet-5-5", "content", content, "stop_reason", stopReason,
                    "usage", Map.of("input_tokens", 1, "output_tokens", 1)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
