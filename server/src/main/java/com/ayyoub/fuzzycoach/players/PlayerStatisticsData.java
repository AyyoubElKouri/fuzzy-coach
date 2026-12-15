package com.ayyoub.fuzzycoach.players;

/**
 * Player summary and aggregated statistics for one season.
 *
 * @param player player description
 * @param statistics aggregated statistics
 * @param season season the statistics belong to
 */
public record PlayerStatisticsData(PlayerSummary player, PlayerStatistics statistics, int season) {}
