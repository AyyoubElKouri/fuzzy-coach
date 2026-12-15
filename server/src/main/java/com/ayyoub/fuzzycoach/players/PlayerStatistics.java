package com.ayyoub.fuzzycoach.players;

import com.ayyoub.fuzzycoach.stats.RawStats;

/**
 * Aggregated raw statistics for one player and one season, across every competition.
 *
 * <p>Rates are percentages between 0 and 100 and are rounded to two decimals so the response stays
 * readable for the UI.
 *
 * @param appearances matches played
 * @param minutes minutes played
 * @param goals goals scored
 * @param shotsOnTarget shots on target
 * @param shotsTotal attempted shots
 * @param goalsPer90 goals per 90 minutes
 * @param shotAccuracy share of shots on target, as a percentage
 * @param dribblesSucceeded successful dribbles
 * @param dribblesAttempted attempted dribbles
 * @param dribblesPer90 successful dribbles per 90 minutes
 * @param dribbleSuccessRate share of successful dribbles, as a percentage
 * @param duelsWon duels won
 * @param duelsTotal duels contested
 * @param duelsWonRate share of duels won, as a percentage
 * @param league most used competition
 */
public record PlayerStatistics(
        int appearances,
        int minutes,
        int goals,
        int shotsOnTarget,
        int shotsTotal,
        double goalsPer90,
        double shotAccuracy,
        int dribblesSucceeded,
        int dribblesAttempted,
        double dribblesPer90,
        double dribbleSuccessRate,
        int duelsWon,
        int duelsTotal,
        double duelsWonRate,
        String league) {

    /**
     * Builds the derived statistics from aggregated totals.
     *
     * @return statistics with computed rates
     */
    public static PlayerStatistics from(
            int appearances,
            int minutes,
            int goals,
            int shotsOnTarget,
            int shotsTotal,
            int dribblesSucceeded,
            int dribblesAttempted,
            int duelsWon,
            int duelsTotal,
            String league) {
        return new PlayerStatistics(
                appearances,
                minutes,
                goals,
                shotsOnTarget,
                shotsTotal,
                round(minutes == 0 ? 0.0 : goals * 90.0 / minutes),
                round(shotsTotal == 0 ? 0.0 : shotsOnTarget * 100.0 / shotsTotal),
                dribblesSucceeded,
                dribblesAttempted,
                round(minutes == 0 ? 0.0 : dribblesSucceeded * 90.0 / minutes),
                round(dribblesAttempted == 0 ? 0.0 : dribblesSucceeded * 100.0 / dribblesAttempted),
                duelsWon,
                duelsTotal,
                round(duelsTotal == 0 ? 0.0 : duelsWon * 100.0 / duelsTotal),
                league);
    }

    /**
     * Converts this player statistics into the normalizer input.
     *
     * @return raw statistics accepted by {@code StatsNormalizer}
     */
    public RawStats toRawStats() {
        return new RawStats(
                goalsPer90, shotAccuracy, dribblesPer90, dribbleSuccessRate, duelsWonRate);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
