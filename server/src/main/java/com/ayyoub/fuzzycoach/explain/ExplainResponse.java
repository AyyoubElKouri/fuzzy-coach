package com.ayyoub.fuzzycoach.explain;

/**
 * Explanation returned to the browser.
 *
 * @param source {@code cloud} for the cloud LLM, {@code local} for Ollama, {@code regles} for the
 *     deterministic fallback
 * @param explanation French explanation, at most five sentences
 */
public record ExplainResponse(String source, String explanation) {}
