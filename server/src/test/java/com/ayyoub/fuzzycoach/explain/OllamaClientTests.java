package com.ayyoub.fuzzycoach.explain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

class OllamaClientTests {

    @Test
    void sendsThePromptToOllamaAndReadsTheAnswer() throws IOException {
        AtomicReference<String> body = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        HttpServer server = startServer(200, "{\"response\":\"Explication locale.\"}", body, path);

        try {
            OllamaClient client = new OllamaClient(
                    new OllamaProperties(true, url(server), "mistral", Duration.ofSeconds(2)));

            String answer = client.generate("Explique ce score.");

            assertEquals("Explication locale.", answer);
            assertEquals("/api/generate", path.get());
            assertTrue(body.get().contains("\"model\":\"mistral\""));
            assertTrue(body.get().contains("\"stream\":false"));
            assertTrue(body.get().contains("Explique ce score."));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void failsWhenOllamaReturnsAnError() throws IOException {
        HttpServer server = startServer(
                500, "{\"error\":\"boom\"}", new AtomicReference<>(), new AtomicReference<>());

        try {
            OllamaClient client = new OllamaClient(
                    new OllamaProperties(true, url(server), "mistral", Duration.ofSeconds(2)));

            assertThrows(LanguageModelException.class, () -> client.generate("Explique."));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void failsWhenTheAnswerIsEmpty() throws IOException {
        HttpServer server = startServer(
                200, "{\"response\":\"\"}", new AtomicReference<>(), new AtomicReference<>());

        try {
            OllamaClient client = new OllamaClient(
                    new OllamaProperties(true, url(server), "mistral", Duration.ofSeconds(2)));

            assertThrows(LanguageModelException.class, () -> client.generate("Explique."));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void failsWhenOllamaIsUnreachable() {
        OllamaClient client = new OllamaClient(new OllamaProperties(
                true, "http://127.0.0.1:1", "mistral", Duration.ofMillis(500)));

        assertThrows(LanguageModelException.class, () -> client.generate("Explique."));
    }

    private static String url(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static HttpServer startServer(
            int status, String response, AtomicReference<String> body, AtomicReference<String> path)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/generate", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

            byte[] payload = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, payload.length);
            exchange.getResponseBody().write(payload);
            exchange.close();
        });
        server.start();

        return server;
    }
}
