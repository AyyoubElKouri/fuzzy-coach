package com.ayyoub.fuzzycoach.stats;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of normalizing raw statistics for the avant-centre engine.
 *
 * <p>Only the characteristics backed by real statistics are computed. Characteristics that cannot
 * be derived from raw data stay under the coach's control and are listed as manual.
 *
 * @param characteristics computed characteristics, in a stable order
 * @param manualCharacteristics characteristics that remain manual sliders
 */
public record NormalizedStats(
        List<ComputedCharacteristic> characteristics, List<String> manualCharacteristics) {

    public NormalizedStats {
        characteristics = List.copyOf(characteristics);
        manualCharacteristics = List.copyOf(manualCharacteristics);
    }

    /**
     * Returns the computed values keyed by characteristic name.
     *
     * @return mutable map ordered like {@link #characteristics()}
     */
    public Map<String, Double> values() {
        Map<String, Double> values = new LinkedHashMap<>();

        for (ComputedCharacteristic characteristic : characteristics) {
            values.put(characteristic.name(), characteristic.value());
        }

        return values;
    }
}
