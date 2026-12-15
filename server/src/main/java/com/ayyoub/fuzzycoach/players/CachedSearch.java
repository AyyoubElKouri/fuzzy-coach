package com.ayyoub.fuzzycoach.players;

import java.util.List;

/**
 * Cached player search, with the instant it was stored.
 *
 * @param savedAt ISO-8601 instant
 * @param players cached matches
 */
public record CachedSearch(String savedAt, List<PlayerSummary> players) {

    public CachedSearch {
        players = List.copyOf(players);
    }
}
