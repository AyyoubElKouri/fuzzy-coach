package com.ayyoub.fuzzycoach.stats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.List;

class StatsNormalizerTests {

    private static final double PRECISION = 1e-9;

    private final StatsNormalizer normalizer = new StatsNormalizer();

    @Test
    void combinesGoalsAndShotAccuracyForFinishing() {
        NormalizedStats stats = normalizer.normalize(new RawStats(0.4, 40.0, 2.75, 52.5, 52.5));

        assertEquals(50.0, value(stats, "finition"), PRECISION);
    }

    @Test
    void finishesAtTheEliteReferenceAndBelowTheWeakOne() {
        assertEquals(
                100.0,
                value(normalizer.normalize(new RawStats(1.2, 85.0, 0.0, 0.0, 0.0)), "finition"),
                PRECISION);
        assertEquals(
                0.0,
                value(normalizer.normalize(new RawStats(0.0, 10.0, 0.0, 0.0, 0.0)), "finition"),
                PRECISION);
        assertEquals(
                60.0,
                value(normalizer.normalize(new RawStats(0.8, 20.0, 0.0, 0.0, 0.0)), "finition"),
                PRECISION);
    }

    @Test
    void combinesDribbleVolumeAndSuccessRate() {
        assertEquals(
                50.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 2.75, 52.5, 0.0)), "dribble"),
                PRECISION);
        assertEquals(
                20.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 1.4, 39.0, 0.0)), "dribble"),
                PRECISION);
        assertEquals(
                100.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 10.0, 90.0, 0.0)), "dribble"),
                PRECISION);
        assertEquals(
                0.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 0.0, 0.0, 0.0)), "dribble"),
                PRECISION);
    }

    @Test
    void scoresPhysicalityFromDuelsWonRate() {
        assertEquals(
                60.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 0.0, 0.0, 56.0)), "physique"),
                PRECISION);
        assertEquals(
                100.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 0.0, 0.0, 80.0)), "physique"),
                PRECISION);
        assertEquals(
                0.0,
                value(normalizer.normalize(new RawStats(0.0, 0.0, 0.0, 0.0, 20.0)), "physique"),
                PRECISION);
    }

    @Test
    void keepsUncomputableCharacteristicsManual() {
        NormalizedStats stats = normalizer.normalize(new RawStats(0.4, 40.0, 2.75, 52.5, 52.5));

        assertEquals(List.of("vitesse", "positionnement", "appels"), stats.manualCharacteristics());
        assertEquals(
                List.of("finition", "dribble", "physique"),
                List.copyOf(stats.values().keySet()));
    }

    @Test
    void exposesFormulaAndDetailedCalculation() {
        NormalizedStats stats = normalizer.normalize(new RawStats(0.4, 40.0, 2.75, 52.5, 52.5));

        for (ComputedCharacteristic characteristic : stats.characteristics()) {
            assertTrue(!characteristic.formula().isBlank(), characteristic.name() + " formula");
            assertTrue(
                    !characteristic.calculation().isBlank(),
                    characteristic.name() + " calculation");
            assertTrue(
                    characteristic.calculation().contains("="), characteristic.name() + " detail");
            assertTrue(
                    !characteristic.rawInputs().isEmpty(), characteristic.name() + " raw inputs");
        }
    }

    @Test
    void staysBetweenZeroAndHundredForEveryCombination() {
        double[] goals = {0.0, 0.4, 0.8, 1.5};
        double[] accuracy = {0.0, 20.0, 40.0, 60.0, 100.0};
        double[] dribbles = {0.0, 2.75, 5.0, 8.0};
        double[] success = {0.0, 30.0, 52.5, 75.0, 100.0};
        double[] duels = {0.0, 35.0, 52.5, 70.0, 100.0};

        for (double goal : goals) {
            for (double shot : accuracy) {
                for (double dribble : dribbles) {
                    for (double dribbleSuccess : success) {
                        for (double duel : duels) {
                            NormalizedStats stats = normalizer.normalize(
                                    new RawStats(goal, shot, dribble, dribbleSuccess, duel));

                            for (ComputedCharacteristic characteristic : stats.characteristics()) {
                                assertTrue(
                                        characteristic.value() >= 0.0
                                                && characteristic.value() <= 100.0,
                                        characteristic.name() + " = " + characteristic.value());
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void rejectsNegativeOrOutOfRangeStatistics() {
        assertThrows(
                IllegalArgumentException.class, () -> new RawStats(-0.1, 40.0, 2.0, 50.0, 50.0));
        assertThrows(
                IllegalArgumentException.class, () -> new RawStats(0.4, 101.0, 2.0, 50.0, 50.0));
        assertThrows(
                IllegalArgumentException.class, () -> new RawStats(0.4, 40.0, -2.0, 50.0, 50.0));
        assertThrows(
                IllegalArgumentException.class, () -> new RawStats(0.4, 40.0, 2.0, 50.0, 120.0));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RawStats(Double.NaN, 40.0, 2.0, 50.0, 50.0));
    }

    @Test
    void rejectsMissingStatistics() {
        assertThrows(IllegalArgumentException.class, () -> normalizer.normalize(null));
    }

    private static double value(NormalizedStats stats, String name) {
        return stats.characteristics().stream()
                .filter(characteristic -> characteristic.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Caractéristique absente : " + name))
                .value();
    }
}
