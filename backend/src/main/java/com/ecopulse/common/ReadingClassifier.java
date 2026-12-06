package com.ecopulse.common;

/**
 * Turns a reading into its category, using the rules in docs/thresholds.md.
 * Air: AirReading -> AirQualityCategory. Water (later): WaterReading -> water status.
 *
 * @param <R> the reading type
 * @param <C> the category type
 */
public interface ReadingClassifier<R, C> {

    /** @throws IllegalArgumentException if a value is outside the valid input range */
    C classify(R reading);
}
