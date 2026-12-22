package com.ayyoub.fuzzycoach.players;

import java.util.Map;

/**
 * On-disk shape of the API-Football cache.
 *
 * @param searches cached searches keyed by lower-cased query
 * @param statistics cached statistics keyed by {@code playerId-season}
 */
public record CacheFile(
        Map<String, CachedSearch> searches, Map<String, CachedStatistics> statistics) {

    public CacheFile {
        searches = searches == null ? Map.of() : Map.copyOf(searches);
        statistics = statistics == null ? Map.of() : Map.copyOf(statistics);
    }

    /**
     * Creates an empty cache.
     *
     * @return cache with no entries
     */
    public static CacheFile empty() {
        return new CacheFile(Map.of(), Map.of());
    }
}
