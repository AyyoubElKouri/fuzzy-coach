package com.ayyoub.fuzzycoach.explain;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ollama client using the JDK HTTP client.
 *
 * <p>Ollama runs locally: no key and no external service are involved. The call is bounded by the
 * configured timeout so a slow model cannot block the UI. It is tried after the cloud provider.
 */
@Component
@Order(2)
public class OllamaClient implements LanguageModel {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final OllamaProperties properties;

    private final HttpClient httpClient;

    /**
     * Creates the client.
     *
     * @param properties Ollama configuration
     */
    public OllamaClient(OllamaProperties properties) {
        this.properties = properties;
        this.httpClient =
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override
    public String source() {
        return "local";
    }

    @Override
    public boolean configured() {
        return properties.enabled();
    }

    @Override
    public String generate(String prompt) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.model());
        payload.put("prompt", prompt);
        payload.put("stream", false);
        payload.put("options", Map.of("temperature", 0.2));

        HttpRequest request = HttpRequest.newBuilder(URI.create(properties.url() + "/api/generate"))
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        MAPPER.writeValueAsString(payload), StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new LanguageModelException(
                        "Ollama a répondu HTTP " + response.statusCode() + ".");
            }

            JsonNode root = MAPPER.readTree(response.body());
            String text = root.path("response").asText("");

            if (text.isBlank()) {
                throw new LanguageModelException("Ollama a renvoyé une réponse vide.");
            }

            return text;
        } catch (HttpTimeoutException error) {
            throw new LanguageModelException(
                    "Délai dépassé pour Ollama (timeout de "
                            + properties.timeout().toMillis() + " ms).",
                    error);
        } catch (IOException error) {
            throw new LanguageModelException("Ollama injoignable : " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new LanguageModelException("Appel Ollama interrompu.", error);
        }
    }
}
