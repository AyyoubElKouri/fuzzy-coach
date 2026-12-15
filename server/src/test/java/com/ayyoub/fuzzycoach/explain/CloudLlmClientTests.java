package com.ayyoub.fuzzycoach.explain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class CloudLlmClientTests {

    private static final String SUCCESS = """
            {"choices":[{"message":{"role":"assistant","content":"Explication cloud."}}]}
            """;

    @Test
    void sendsThePromptToTheChatCompletionsEndpoint() throws IOException {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = startServer(200, SUCCESS, Duration.ZERO, authorization, path, body);

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            String answer = client.generate("Explique ce score.");

            assertEquals("Explication cloud.", answer);
            assertEquals("/chat/completions", path.get());
            assertEquals("Bearer secret-key", authorization.get());
            assertTrue(body.get().contains("\"model\":\"groq-test\""));
            assertTrue(body.get().contains("\"messages\""));
            assertTrue(body.get().contains("Explique ce score."));
            assertTrue(body.get().contains("\"stream\":false"));

            Matcher maxTokens =
                    Pattern.compile("\"max_tokens\"\\s*:\\s*(\\d+)").matcher(body.get());
            assertTrue(maxTokens.find(), "max_tokens doit être envoyé");
            assertTrue(
                    Integer.parseInt(maxTokens.group(1)) >= 800,
                    "le budget doit laisser de la place au raisonnement et à la réponse");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void usesContentAndIgnoresReasoning() throws IOException {
        String response = """
                {"choices":[{"message":{"role":"assistant",
                "content":"Explication finale.",
                "reasoning":"Je réfléchis longuement avant de répondre."},
                "finish_reason":"stop"}]}
                """;
        HttpServer server = startServer(
                200,
                response,
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            String answer = client.generate("Explique ce score.");

            assertEquals("Explication finale.", answer);
            assertFalse(
                    answer.contains("réfléchis"), "le raisonnement ne doit jamais être la réponse");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fallsBackWhenContentIsEmptyEvenWithReasoning() throws IOException {
        String response = """
                {"choices":[{"message":{"content":"   ",
                "reasoning":"Raisonnement interne très long."},
                "finish_reason":"stop"}]}
                """;
        HttpServer server = startServer(
                200,
                response,
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("réponse vide"));
            assertFalse(failure.getMessage().contains("Raisonnement interne"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void fallsBackWhenContentIsTruncated() throws IOException {
        String response = """
                {"choices":[{"message":{"content":"Début de réponse"},
                "finish_reason":"length"}]}
                """;
        HttpServer server = startServer(
                200,
                response,
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("tronquée"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void clearsTheErrorForARejectedApiKey() throws IOException {
        HttpServer server = startServer(
                401,
                "{\"error\":\"invalid key\"}",
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("401"));
            assertTrue(failure.getMessage().contains("Clé API"));
            assertFalse(failure.getMessage().contains("secret-key"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void clearsTheErrorForAQuotaExceededResponse() throws IOException {
        HttpServer server = startServer(
                429,
                "{\"error\":\"rate limit\"}",
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("429"));
            assertTrue(failure.getMessage().contains("Quota"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsATimeoutWithoutHanging() throws IOException {
        HttpServer server = startServer(
                200,
                SUCCESS,
                Duration.ofMillis(1500),
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofMillis(300)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("Délai dépassé"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsAnEmptyAnswer() throws IOException {
        HttpServer server = startServer(
                200,
                "{\"choices\":[{\"message\":{\"content\":\"   \"}}]}",
                Duration.ZERO,
                new AtomicReference<>(),
                new AtomicReference<>(),
                new AtomicReference<>());

        try {
            CloudLlmClient client =
                    new CloudLlmClient(properties(url(server), Duration.ofSeconds(2)));

            LanguageModelException failure =
                    assertThrows(LanguageModelException.class, () -> client.generate("Explique."));

            assertTrue(failure.getMessage().contains("réponse vide"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void makesNoCloudCallWithoutApiKey() throws IOException {
        AtomicReference<String> path = new AtomicReference<>();
        HttpServer server = startServer(
                200,
                SUCCESS,
                Duration.ZERO,
                new AtomicReference<>(),
                path,
                new AtomicReference<>());

        try {
            CloudLlmClient client = new CloudLlmClient(
                    new LlmProperties(url(server), "", "groq-test", Duration.ofSeconds(2)));

            assertFalse(client.configured());
            assertThrows(LanguageModelException.class, () -> client.generate("Explique."));
            assertNull(path.get(), "aucune requête HTTP ne doit partir sans clé");
        } finally {
            server.stop(0);
        }
    }

    private static LlmProperties properties(String baseUrl, Duration timeout) {
        return new LlmProperties(baseUrl, "secret-key", "groq-test", timeout);
    }

    private static String url(HttpServer server) {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static HttpServer startServer(
            int status,
            String response,
            Duration delay,
            AtomicReference<String> authorization,
            AtomicReference<String> path,
            AtomicReference<String> body)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

            if (!delay.isZero()) {
                try {
                    Thread.sleep(delay.toMillis());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            }

            try {
                byte[] payload = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, payload.length);
                exchange.getResponseBody().write(payload);
            } catch (IOException ignored) {
                // The client may have timed out and closed the connection.
            } finally {
                exchange.close();
            }
        });
        server.start();

        return server;
    }
}
