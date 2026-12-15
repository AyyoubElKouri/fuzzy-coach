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
import java.util.List;
import java.util.Map;

/**
 * Free cloud LLM using the OpenAI {@code chat/completions} format.
 *
 * <p>Works with any compatible provider, for example Groq. The API key travels in the
 * {@code Authorization} header and is never logged. This provider is tried before the local Ollama
 * model, but only when the key, the base URL and the model are all configured.
 */
@Component
@Order(1)
public class CloudLlmClient implements LanguageModel {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /**
     * Leaves room for the model reasoning plus the final answer.
     *
     * <p>Reasoning models such as {@code openai/gpt-oss-120b} spend many tokens in
     * {@code message.reasoning} before writing {@code message.content}; a small budget truncates the
     * content and makes the answer unusable.
     */
    private static final int MAX_TOKENS = 1500;

    private final LlmProperties properties;

    private final HttpClient httpClient;

    /**
     * Creates the client.
     *
     * @param properties cloud provider configuration
     */
    public CloudLlmClient(LlmProperties properties) {
        this.properties = properties;
        this.httpClient =
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override
    public String source() {
        return "cloud";
    }

    @Override
    public boolean configured() {
        return properties.configured();
    }

    @Override
    public String generate(String prompt) {
        if (!configured()) {
            throw new LanguageModelException("Le LLM cloud n'est pas configuré.");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.model());
        payload.put("messages", List.of(Map.of("role", "user", "content", prompt)));
        payload.put("temperature", 0.2);
        payload.put("max_tokens", MAX_TOKENS);
        payload.put("stream", false);

        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(properties.baseUrl() + "/chat/completions"))
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + properties.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(
                        MAPPER.writeValueAsString(payload), StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();

            if (status == 401) {
                throw new LanguageModelException("Clé API du LLM cloud refusée (HTTP 401).");
            }

            if (status == 429) {
                throw new LanguageModelException("Quota du LLM cloud atteint (HTTP 429).");
            }

            if (status < 200 || status >= 300) {
                throw new LanguageModelException("Le LLM cloud a répondu HTTP " + status + ".");
            }

            JsonNode choice = MAPPER.readTree(response.body()).path("choices").path(0);

            // Only message.content is the answer. Reasoning models also return
            // message.reasoning, which is internal chain-of-thought and must never be shown to the
            // user nor used as the explanation.
            String text = choice.path("message").path("content").asText("");
            String finishReason = choice.path("finish_reason").asText("");

            if (text.isBlank()) {
                throw new LanguageModelException("Le LLM cloud a renvoyé une réponse vide.");
            }

            if ("length".equals(finishReason)) {
                throw new LanguageModelException(
                        "Le LLM cloud a renvoyé une réponse tronquée (budget de tokens épuisé).");
            }

            return text;
        } catch (HttpTimeoutException error) {
            throw new LanguageModelException(
                    "Délai dépassé pour le LLM cloud (timeout de "
                            + properties.timeout().toMillis() + " ms).",
                    error);
        } catch (IOException error) {
            throw new LanguageModelException(
                    "LLM cloud injoignable : " + error.getMessage(), error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new LanguageModelException("Appel au LLM cloud interrompu.", error);
        }
    }
}
