package com.ecopulse.air;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Boundary tests required by docs/thresholds.md section 1. Plain unit test: no Spring context. */
class AirQualityClassifierTest {

    private final AirQualityClassifier classifier = new AirQualityClassifier();

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    // Both sides of every PM2.5 breakpoint, plus the rounding rule (1 decimal place, half up).
    @ParameterizedTest(name = "PM2.5 {0} -> {1}")
    @CsvSource({
            "0.0,   GOOD",
            "9.0,   GOOD",
            "9.1,   MODERATE",
            "35.4,  MODERATE",
            "35.5,  UNHEALTHY_SENSITIVE",
            "55.4,  UNHEALTHY_SENSITIVE",
            "55.5,  UNHEALTHY",
            "125.4, UNHEALTHY",
            "125.5, VERY_UNHEALTHY",
            "225.4, VERY_UNHEALTHY",
            "225.5, HAZARDOUS",
            "1000,  HAZARDOUS",
            "9.04,  GOOD",       // rounds to 9.0
            "9.05,  MODERATE"    // rounds to 9.1
    })
    void pm25Breakpoints(String pm25, AirQualityCategory expected) {
        assertEquals(expected, classifier.classifyPm25(d(pm25)));
        // Through the combined method too, with PM10 at its lowest so PM2.5 decides.
        assertEquals(expected, classifier.classify(d(pm25), d("0")));
    }

    // Both sides of every PM10 breakpoint, plus the rounding rule (whole number, half up).
    @ParameterizedTest(name = "PM10 {0} -> {1}")
    @CsvSource({
            "0,    GOOD",
            "54,   GOOD",
            "55,   MODERATE",
            "154,  MODERATE",
            "155,  UNHEALTHY_SENSITIVE",
            "254,  UNHEALTHY_SENSITIVE",
            "255,  UNHEALTHY",
            "354,  UNHEALTHY",
            "355,  VERY_UNHEALTHY",
            "424,  VERY_UNHEALTHY",
            "425,  HAZARDOUS",
            "1000, HAZARDOUS",
            "54.4, GOOD",        // rounds to 54
            "54.5, MODERATE"     // rounds to 55
    })
    void pm10Breakpoints(String pm10, AirQualityCategory expected) {
        assertEquals(expected, classifier.classifyPm10(d(pm10)));
        assertEquals(expected, classifier.classify(d("0"), d(pm10)));
    }

    @Test
    void worseOfTheTwoWins_pm10Worse() {
        // PM2.5 GOOD, PM10 UNHEALTHY
        assertEquals(AirQualityCategory.UNHEALTHY, classifier.classify(d("5.0"), d("300")));
    }

    @Test
    void worseOfTheTwoWins_pm25Worse() {
        // PM2.5 VERY_UNHEALTHY, PM10 MODERATE
        assertEquals(AirQualityCategory.VERY_UNHEALTHY, classifier.classify(d("150.0"), d("100")));
    }

    @Test
    void classifyReading_usesBothValues() {
        AirReading reading = new AirReading(null, d("40.0"), d("60.0"), null, "SIMULATED", null);
        // PM2.5 UNHEALTHY_SENSITIVE, PM10 MODERATE
        assertEquals(AirQualityCategory.UNHEALTHY_SENSITIVE, classifier.classify(reading));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.1", "-5", "1000.1", "5000"})
    void invalidValues_rejected(String value) {
        assertThrows(IllegalArgumentException.class, () -> classifier.classifyPm25(d(value)));
        assertThrows(IllegalArgumentException.class, () -> classifier.classifyPm10(d(value)));
    }

    @Test
    void null_rejected() {
        assertThrows(IllegalArgumentException.class, () -> classifier.classify(null, d("10")));
    }
}
