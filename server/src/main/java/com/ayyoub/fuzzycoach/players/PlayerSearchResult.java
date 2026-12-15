package com.ayyoub.fuzzycoach.players;

import java.util.List;

/**
 * Search result, including where the data came from.
 *
 * @param source {@code api-football}, {@code cache} or {@code demo}
 * @param message clear explanation, especially when a fallback was used
 * @param players matching players
 */
public record PlayerSearchResult(String source, String message, List<PlayerSummary> players) {

    public PlayerSearchResult {
        players = List.copyOf(players);
    }
}
