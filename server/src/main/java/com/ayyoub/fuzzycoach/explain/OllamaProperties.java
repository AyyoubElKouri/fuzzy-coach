package com.ayyoub.fuzzycoach.explain;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration of the local Ollama model.
 *
 * @param enabled whether the local Ollama provider may be called
 * @param url Ollama base URL, without a trailing slash
 * @param model model name, for example {@code llama3.2}
 * @param timeout HTTP timeout of one explanation request
 */
@ConfigurationProperties(prefix = "fuzzycoach.ollama")
public record OllamaProperties(Boolean enabled, String url, String model, Duration timeout) {

    /**
     * Normalises the values and applies the defaults.
     */
    public OllamaProperties {
        enabled = enabled == null || enabled;
        url = url == null || url.isBlank() ? "http://localhost:11434" : url.replaceAll("/+$", "");
        model = model == null || model.isBlank() ? "llama3.2" : model.trim();
        timeout = timeout == null ? Duration.ofSeconds(20) : timeout;
    }
}
