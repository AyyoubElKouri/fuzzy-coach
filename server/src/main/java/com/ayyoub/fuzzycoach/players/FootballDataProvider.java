package com.ayyoub.fuzzycoach.players;

import java.util.List;

/**
 * Backend source of real player data, implemented by API-Football.
 */
public interface FootballDataProvider {

    /**
     * Searches players by name inside one league and one season.
     *
     * <p>API-Football requires {@code league} and {@code season} alongside {@code search}. This
     * method performs exactly one HTTP request.
     *
     * @param name full or partial name, at least three characters
     * @param league API-Football league identifier, for example {@code 140} for La Liga
     * @param season season to read
     * @return matching players
     */
    List<PlayerSummary> search(String name, int league, int season);

    /**
     * Loads and aggregates one player's statistics for a season.
     *
     * @param playerId provider identifier
     * @param season season to read
     * @return player description and aggregated statistics
     */
    PlayerStatisticsData statistics(String playerId, int season);
}
