package com.ayyoub.fuzzycoach.players;

import java.util.List;

/**
 * Characteristics of one player, either computed from real statistics or illustrative.
 *
 * @param source {@code api-football}, {@code cache} or {@code demo}
 * @param message clear explanation, especially when a fallback was used
 * @param season season used for the statistics, or {@code null} for demo data
 * @param player player description
 * @param statistics aggregated raw statistics, or {@code null} for demo data
 * @param characteristics computed and manual characteristics, in display order
 */
public record PlayerCharacteristicsResult(
        String source,
        String message,
        Integer season,
        PlayerSummary player,
        PlayerStatistics statistics,
        List<CharacteristicView> characteristics) {

    public PlayerCharacteristicsResult {
        characteristics = List.copyOf(characteristics);
    }
}
