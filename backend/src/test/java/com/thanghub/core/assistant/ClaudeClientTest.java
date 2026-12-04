package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ClaudeClientTest {
    private static ClaudeClient client(String key, String model, String url, Duration timeout) {
        return new ClaudeClient(key, model, url, timeout);
    }

    @Test
    void aSlowAnswerAndItsRetryStayWithinTheTimeLeft() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        try {
            ClaudeClient client = client("k", "claude-sonnet-5-5",
                    "http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofMillis(400));
            var params = client.request("s", List.of()).addUserMessage("x").build();
            long start = System.nanoTime();
            assertThatThrownBy(() -> client.send(params, Duration.ofMillis(600)))
                    .isInstanceOf(ChatService.Unavailable.class);
            assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(2000));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fallbackIsOnlySentToModelsThatTakeItAndNoKeyMeansOff() {
        assertThat(client("k", "claude-haiku-5-5", "http://localhost", Duration.ofSeconds(1))
                .request("s", List.of()).addUserMessage("x").build().fallbacks()).isEmpty();
        assertThat(client("", "claude-sonnet-5-5", "http://localhost", Duration.ofSeconds(1)).configured()).isFalse();
    }
}
