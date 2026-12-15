package com.ayyoub.fuzzycoach.explain;

import java.util.Map;

/**
 * One characteristic sent for explanation.
 *
 * @param name characteristic name
 * @param value crisp value between 0 and 100
 * @param degrees membership degree of each term
 */
public record CharacteristicInput(String name, Double value, Map<String, Double> degrees) {

    public CharacteristicInput {
        degrees = degrees == null ? Map.of() : Map.copyOf(degrees);
    }
}
