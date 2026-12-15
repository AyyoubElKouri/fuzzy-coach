package com.ayyoub.fuzzycoach.explain;

/**
 * One explanation provider, tried in order until one answers.
 *
 * <p>Providers are Spring beans ordered with {@code @Order}: cloud LLM first, then local Ollama.
 * The rule-based explanation is the last resort handled by {@link ExplanationService}.
 */
@FunctionalInterface
public interface LanguageModel {

    /**
     * Short source identifier returned to the browser.
     *
     * <p>Defaults to {@code local} so a test stub only has to implement {@link #generate(String)}.
     *
     * @return {@code cloud} or {@code local}
     */
    default String source() {
        return "local";
    }

    /**
     * Tells whether this provider has everything it needs to be called.
     *
     * <p>A cloud provider without an API key is skipped without any HTTP call.
     *
     * @return {@code true} when the provider can be called
     */
    default boolean configured() {
        return true;
    }

    /**
     * Generates one answer from a prompt.
     *
     * @param prompt instruction and data sent to the model
     * @return generated text
     * @throws LanguageModelException when the model is unavailable, too slow or answers badly
     */
    String generate(String prompt);
}
