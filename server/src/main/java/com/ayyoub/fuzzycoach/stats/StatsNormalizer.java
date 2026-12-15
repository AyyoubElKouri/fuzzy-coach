package com.ayyoub.fuzzycoach.stats;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Converts raw football statistics into 0-100 characteristics for the avant-centre engine.
 *
 * <p>Each formula maps a raw metric linearly from a reference threshold scoring 0 to a reference
 * threshold scoring 100, then clamps the result to the 0-100 range. Values below the low reference
 * therefore score 0, and values above the elite reference score 100.
 *
 * <p>Only finishing, dribbling and physicality can be derived from raw statistics. Speed,
 * positioning and off-ball runs cannot: they stay manual sliders.
 */
@Service
public class StatsNormalizer {

    /*
     * Reference thresholds: the weak value scores 0 and the elite value scores 100.
     * Between both bounds the score is linear, outside them it is clamped.
     */

    /** Buts par 90 minutes : 0 but = 0 point, 0,80 but = 100 points (rythme d'un buteur d'élite). */
    private static final ReferenceBounds GOALS_PER_90 = new ReferenceBounds(0.0, 0.8);

    /** Précision des tirs : 20 % = 0 point, 60 % = 100 points. */
    private static final ReferenceBounds SHOT_ACCURACY = new ReferenceBounds(20.0, 60.0);

    /** Dribbles réussis par 90 minutes : 0,5 = 0 point, 5,0 = 100 points. */
    private static final ReferenceBounds DRIBBLES_PER_90 = new ReferenceBounds(0.5, 5.0);

    /** Taux de réussite des dribbles : 30 % = 0 point, 75 % = 100 points. */
    private static final ReferenceBounds DRIBBLE_SUCCESS_RATE = new ReferenceBounds(30.0, 75.0);

    /** Taux de duels gagnés : 35 % = 0 point, 70 % = 100 points. */
    private static final ReferenceBounds DUELS_WON_RATE = new ReferenceBounds(35.0, 70.0);

    // Pondérations de la finition (somme = 1) : les buts pèsent davantage que la précision.
    private static final double GOALS_WEIGHT = 0.6;
    private static final double SHOT_ACCURACY_WEIGHT = 0.4;

    // Pondérations du dribble (somme = 1) : volume et efficacité comptent autant.
    private static final double DRIBBLES_WEIGHT = 0.5;
    private static final double DRIBBLE_SUCCESS_WEIGHT = 0.5;

    private static final String FINISHING_FORMULA =
            "60 % buts/90 (0–0,80) + 40 % précision des tirs (20–60 %)";

    private static final String DRIBBLING_FORMULA =
            "50 % dribbles réussis/90 (0,5–5,0) + 50 % taux de réussite (30–75 %)";

    private static final String PHYSICALITY_FORMULA = "100 % taux de duels gagnés (35–70 %)";

    private static final List<String> MANUAL_CHARACTERISTICS =
            List.of("vitesse", "positionnement", "appels");

    /**
     * Normalizes raw statistics into computed characteristics and lists the manual ones.
     *
     * @param stats raw statistics, with rates expressed as percentages
     * @return computed characteristics plus the names that remain manual
     */
    public NormalizedStats normalize(RawStats stats) {
        if (stats == null) {
            throw new IllegalArgumentException("Les statistiques brutes sont requises");
        }

        double goalsScore = GOALS_PER_90.score(stats.goalsPer90());
        double shotAccuracyScore = SHOT_ACCURACY.score(stats.shotAccuracy());
        double finishing =
                clamp(GOALS_WEIGHT * goalsScore + SHOT_ACCURACY_WEIGHT * shotAccuracyScore);

        double dribblesScore = DRIBBLES_PER_90.score(stats.dribblesPer90());
        double dribbleSuccessScore = DRIBBLE_SUCCESS_RATE.score(stats.dribbleSuccessRate());
        double dribbling = clamp(
                DRIBBLES_WEIGHT * dribblesScore + DRIBBLE_SUCCESS_WEIGHT * dribbleSuccessScore);

        double physicality = DUELS_WON_RATE.score(stats.duelsWonRate());

        List<ComputedCharacteristic> characteristics = List.of(
                new ComputedCharacteristic(
                        "finition",
                        finishing,
                        FINISHING_FORMULA,
                        finishingCalculation(stats, goalsScore, shotAccuracyScore, finishing),
                        Map.of(
                                "butsPar90",
                                stats.goalsPer90(),
                                "precisionTirs",
                                stats.shotAccuracy())),
                new ComputedCharacteristic(
                        "dribble",
                        dribbling,
                        DRIBBLING_FORMULA,
                        dribblingCalculation(stats, dribblesScore, dribbleSuccessScore, dribbling),
                        Map.of(
                                "dribblesPar90",
                                stats.dribblesPer90(),
                                "tauxReussiteDribbles",
                                stats.dribbleSuccessRate())),
                new ComputedCharacteristic(
                        "physique",
                        physicality,
                        PHYSICALITY_FORMULA,
                        physicalityCalculation(stats, physicality),
                        Map.of("tauxDuelsGagnes", stats.duelsWonRate())));

        return new NormalizedStats(characteristics, MANUAL_CHARACTERISTICS);
    }

    private static String finishingCalculation(
            RawStats stats, double goalsScore, double shotAccuracyScore, double finishing) {
        return "buts/90 : " + decimal(stats.goalsPer90()) + " → " + decimal(goalsScore)
                + " ; précision : " + decimal(stats.shotAccuracy()) + " % → "
                + decimal(shotAccuracyScore)
                + " ; finition = 0,6×" + decimal(goalsScore) + " + 0,4×"
                + decimal(shotAccuracyScore)
                + " = " + decimal(finishing);
    }

    private static String dribblingCalculation(
            RawStats stats, double dribblesScore, double dribbleSuccessScore, double dribbling) {
        return "dribbles/90 : " + decimal(stats.dribblesPer90()) + " → " + decimal(dribblesScore)
                + " ; réussite : " + decimal(stats.dribbleSuccessRate()) + " % → "
                + decimal(dribbleSuccessScore) + " ; dribble = 0,5×" + decimal(dribblesScore)
                + " + 0,5×"
                + decimal(dribbleSuccessScore) + " = " + decimal(dribbling);
    }

    private static String physicalityCalculation(RawStats stats, double physicality) {
        return "duels gagnés : " + decimal(stats.duelsWonRate()) + " % → " + decimal(physicality)
                + " ; physique = " + decimal(physicality);
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(100.0, value));
    }

    private static String decimal(double value) {
        return String.format(Locale.FRANCE, "%.2f", value)
                .replaceAll("0+$", "")
                .replaceAll(",$", "");
    }

    /**
     * Linear mapping between a weak reference scoring 0 and an elite reference scoring 100.
     *
     * @param weak raw value scoring 0
     * @param elite raw value scoring 100
     */
    private record ReferenceBounds(double weak, double elite) {

        private ReferenceBounds {
            if (!(elite > weak)) {
                throw new IllegalArgumentException(
                        "Les bornes de référence doivent être croissantes");
            }
        }

        private double score(double raw) {
            return clamp((raw - weak) / (elite - weak) * 100.0);
        }
    }
}
