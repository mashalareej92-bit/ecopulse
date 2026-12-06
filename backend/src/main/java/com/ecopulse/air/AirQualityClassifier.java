package com.ecopulse.air;

import com.ecopulse.common.ReadingClassifier;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Classifies air readings with the US EPA breakpoints in docs/thresholds.md section 1.
 * PM2.5 and PM10 are classified separately; the reading's category is the worse of the two.
 * If thresholds.md changes, change the tables below and AirQualityClassifierTest in the same PR.
 */
@Component
public class AirQualityClassifier implements ReadingClassifier<AirReading, AirQualityCategory> {

    private static final BigDecimal MIN_VALUE = BigDecimal.ZERO;
    private static final BigDecimal MAX_VALUE = new BigDecimal("1000");

    // Upper bound (inclusive) of each category, GOOD to VERY_UNHEALTHY. Anything above is HAZARDOUS.
    private static final BigDecimal[] PM25_UPPER = {
            new BigDecimal("9.0"), new BigDecimal("35.4"), new BigDecimal("55.4"),
            new BigDecimal("125.4"), new BigDecimal("225.4")};
    private static final BigDecimal[] PM10_UPPER = {
            new BigDecimal("54"), new BigDecimal("154"), new BigDecimal("254"),
            new BigDecimal("354"), new BigDecimal("424")};

    @Override
    public AirQualityCategory classify(AirReading reading) {
        return classify(reading.getPm25(), reading.getPm10());
    }

    /** Used by the simulator, which needs the category before it creates the reading. */
    public AirQualityCategory classify(BigDecimal pm25, BigDecimal pm10) {
        return classifyPm25(pm25).worse(classifyPm10(pm10));
    }

    /** EPA rounds PM2.5 to 1 decimal place before comparing (e.g. 9.04 -> 9.0 -> GOOD). */
    public AirQualityCategory classifyPm25(BigDecimal pm25) {
        check("pm25", pm25);
        return lookup(pm25.setScale(1, RoundingMode.HALF_UP), PM25_UPPER);
    }

    /** EPA rounds PM10 to a whole number before comparing (e.g. 54.4 -> 54 -> GOOD). */
    public AirQualityCategory classifyPm10(BigDecimal pm10) {
        check("pm10", pm10);
        return lookup(pm10.setScale(0, RoundingMode.HALF_UP), PM10_UPPER);
    }

    private static AirQualityCategory lookup(BigDecimal value, BigDecimal[] upperBounds) {
        AirQualityCategory[] categories = AirQualityCategory.values();
        for (int i = 0; i < upperBounds.length; i++) {
            if (value.compareTo(upperBounds[i]) <= 0) {
                return categories[i];
            }
        }
        return AirQualityCategory.HAZARDOUS;
    }

    private static void check(String name, BigDecimal value) {
        if (value == null || value.compareTo(MIN_VALUE) < 0 || value.compareTo(MAX_VALUE) > 0) {
            throw new IllegalArgumentException(name + " must be between 0 and 1000, was " + value);
        }
    }
}
