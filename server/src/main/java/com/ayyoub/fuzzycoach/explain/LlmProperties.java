package com.ayyoub.fuzzycoach.explain;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the free cloud LLM, compatible with the OpenAI chat completions format.
 *
 * <p>The key only comes from the environment or from the local, git-ignored {@code .env} file. It is
 * never written in a configuration file or logged.
 *
 * @param baseUrl provider base URL, for example {@code https://api.groq.com/openai/v1}
 * @param apiKey bearer token sent to the provider
 * @param model model name accepted by the provider
 * @param timeout HTTP timeout of one explanation request
 */
@ConfigurationProperties(prefix = "fuzzycoach.llm")
public record LlmProperties(String baseUrl, String apiKey, String model, Duration timeout) {

    /**
     * Normalises the values and applies the defaults.
     */
    public LlmProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "" : baseUrl.trim().replaceAll("/+$", "");
        apiKey = apiKey == null ? "" : apiKey.trim();
        model = model == null ? "" : model.trim();
        timeout = timeout == null ? Duration.ofSeconds(20) : timeout;
    }

    /**
     * Tells whether the cloud provider can be called.
     *
     * <p>When the API key is absent, no cloud request is made at all.
     *
     * @return {@code true} when the URL, the key and the model are all present
     */
    public boolean configured() {
        return !baseUrl.isEmpty() && !apiKey.isEmpty() && !model.isEmpty();
    }
}
