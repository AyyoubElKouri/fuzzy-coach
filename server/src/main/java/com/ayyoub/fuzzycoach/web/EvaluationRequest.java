package com.ayyoub.fuzzycoach.web;

import java.util.Map;

/**
 * Body of an evaluation request: a full engine configuration and the crisp value of every input.
 *
 * @param engine engine configuration, in the JSON shape accepted by {@code FuzzyEngineLoader}
 * @param values input variable names mapped to their crisp values
 */
public record EvaluationRequest(Map<String, Object> engine, Map<String, Double> values) {}
