package com.ayyoub.fuzzycoach.stats;

/**
 * Raw football statistics used to compute the avant-centre characteristics.
 *
 * <p>Rates are expressed as percentages between 0 and 100 (for example {@code 57.5} for 57.5 %).
 * Volume metrics are expressed per 90 minutes played.
 *
 * @param goalsPer90 goals scored per 90 minutes
 * @param shotAccuracy share of shots on target, as a percentage
 * @param dribblesPer90 successful dribbles per 90 minutes
 * @param dribbleSuccessRate share of attempted dribbles that succeed, as a percentage
 * @param duelsWonRate share of duels won, as a percentage
 */
public record RawStats(
        double goalsPer90,
        double shotAccuracy,
        double dribblesPer90,
        double dribbleSuccessRate,
        double duelsWonRate) {

    public RawStats {
        requirePositive("buts par 90 minutes", goalsPer90);
        requirePercentage("précision des tirs", shotAccuracy);
        requirePositive("dribbles réussis par 90 minutes", dribblesPer90);
        requirePercentage("taux de réussite des dribbles", dribbleSuccessRate);
        requirePercentage("taux de duels gagnés", duelsWonRate);
    }

    private static void requirePositive(String label, double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(
                    "Statistique invalide : " + label + " doit être un nombre positif");
        }
    }

    private static void requirePercentage(String label, double value) {
        if (!Double.isFinite(value) || value < 0.0 || value > 100.0) {
            throw new IllegalArgumentException(
                    "Statistique invalide : " + label + " doit être comprise entre 0 et 100");
        }
    }
}
