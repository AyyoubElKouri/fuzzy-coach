package com.ayyoub.fuzzycoach.players;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Illustrative demo player used when API-Football is unavailable or not configured.
 *
 * @param id readable identifier
 * @param name full name
 * @param club fictitious club
 * @param position playing position
 * @param age age in years
 * @param characteristics illustrative notes between 0 and 100
 */
public record DemoPlayer(
        String id,
        String name,
        String club,
        String position,
        int age,
        Map<String, Integer> characteristics) {

    public DemoPlayer {
        characteristics = Collections.unmodifiableMap(new LinkedHashMap<>(characteristics));
    }
}
