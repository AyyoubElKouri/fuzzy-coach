package com.ayyoub.fuzzycoach.players;

/**
 * Cached player statistics, with the instant it was stored.
 *
 * @param savedAt ISO-8601 instant
 * @param player player description
 * @param statistics aggregated statistics
 * @param season season the statistics belong to
 */
public record CachedStatistics(
        String savedAt, PlayerSummary player, PlayerStatistics statistics, int season) {}
