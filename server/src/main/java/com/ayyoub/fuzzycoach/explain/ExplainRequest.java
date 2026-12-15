package com.ayyoub.fuzzycoach.explain;

import java.util.List;

/**
 * Data the browser sends to explain a striker score.
 *
 * @param player player name, or {@code null} for a custom profile
 * @param score score between 0 and 100
 * @param characteristics characteristics and their membership degrees
 * @param rules activated rules
 */
public record ExplainRequest(
        String player,
        Double score,
        List<CharacteristicInput> characteristics,
        List<RuleInput> rules) {

    public ExplainRequest {
        characteristics = characteristics == null ? List.of() : List.copyOf(characteristics);
        rules = rules == null ? List.of() : List.copyOf(rules);
    }
}
