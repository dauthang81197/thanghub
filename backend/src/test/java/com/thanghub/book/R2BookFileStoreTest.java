package com.thanghub.book;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

/** The requests the R2 client really sends, against a local stand-in. */
class R2BookFileStoreTest {

    @Test
    void isOffUnlessEverySettingIsThere() {
        assertThat(new R2BookFileStore("", "", "", "").configured()).isFalse();
        assertThat(new R2BookFileStore("https://x.r2.cloudflarestorage.com", "id", "", "b").configured()).isFalse();
        assertThat(new R2BookFileStore("https://x.r2.cloudflarestorage.com", "id", "secret", "b").configured()).isTrue();
    }

    @Test
    void staysOffInsteadOfStoppingTheAppWhenTheEndpointIsMistyped() {
        assertThat(new R2BookFileStore("x.r2.cloudflarestorage.com", "id", "secret", "b").configured()).isFalse();
        assertThat(new R2BookFileStore("https://<account id>.r2", "id", "secret", "b").configured()).isFalse();
    }

    @Test
    void putsReadsAndDeletesInTheBucketByPathWithThePlainBytes() throws Exception {
        List<String> calls = new ArrayList<>();
        byte[][] stored = new byte[1][];
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String method = exchange.getRequestMethod();
            calls.add(method + " " + exchange.getRequestURI().getPath());
            if (method.equals("PUT")) {
                stored[0] = exchange.getRequestBody().readAllBytes();
                exchange.getResponseHeaders().add("ETag", "\"1\"");
                exchange.sendResponseHeaders(200, -1);
            } else if (method.equals("GET")) {
                exchange.sendResponseHeaders(200, stored[0].length);
                exchange.getResponseBody().write(stored[0]);
            } else {
                exchange.sendResponseHeaders(204, -1);
            }
            exchange.close();
        });
        server.start();
        try {
            R2BookFileStore store = new R2BookFileStore(
                    "http://127.0.0.1:" + server.getAddress().getPort(), "id", "secret", "library");
            byte[] bytes = "%PDF-1.7 hello".getBytes();
            // Every stream handed to the SDK must end up closed; closing one twice is harmless.
            Set<InputStream> open = ConcurrentHashMap.newKeySet();
            store.put("books/a/b.pdf", () -> {
                InputStream in = new ByteArrayInputStream(bytes) {
                    @Override
                    public void close() {
                        open.remove(this);
                    }
                };
                open.add(in);
                return in;
            }, bytes.length);
            assertThat(open).isEmpty();
            assertThat(stored[0]).isEqualTo(bytes);
            try (InputStream in = store.open("books/a/b.pdf")) {
                assertThat(in.readAllBytes()).isEqualTo(bytes);
            }
            store.delete("books/a/b.pdf");
            assertThat(calls).containsExactly(
                    "PUT /library/books/a/b.pdf", "GET /library/books/a/b.pdf", "DELETE /library/books/a/b.pdf");
        } finally {
            server.stop(0);
        }
    }
}
