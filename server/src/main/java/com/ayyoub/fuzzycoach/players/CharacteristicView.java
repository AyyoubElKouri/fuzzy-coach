package com.ayyoub.fuzzycoach.players;

/**
 * One characteristic shown to the user, computed or manual.
 *
 * @param name characteristic name, matching an engine input
 * @param value computed value between 0 and 100, or {@code null} for a manual characteristic
 * @param formula human-readable formula and its reference bounds
 * @param calculation detailed computation for the supplied statistics
 * @param manual {@code true} when the characteristic cannot be derived from raw statistics
 */
public record CharacteristicView(
        String name, Double value, String formula, String calculation, boolean manual) {}
