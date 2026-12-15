package com.ayyoub.fuzzycoach.stats;

import java.util.Map;

/**
 * One characteristic computed from raw statistics.
 *
 * @param name characteristic name, matching an engine input such as {@code finition}
 * @param value computed value, always between 0 and 100
 * @param formula human-readable formula, including its reference bounds
 * @param calculation human-readable detail of the computation for the supplied statistics
 * @param rawInputs raw statistics that fed the formula
 */
public record ComputedCharacteristic(
        String name,
        double value,
        String formula,
        String calculation,
        Map<String, Double> rawInputs) {

    public ComputedCharacteristic {
        rawInputs = Map.copyOf(rawInputs);
    }
}
