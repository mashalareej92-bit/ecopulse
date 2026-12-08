package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.water.WaterLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** docs/thresholds.md alert rules, with no Spring context. */
class AlertRulesTest {

    private static Optional<AlertSeverity> expected(String name) {
        return "NONE".equals(name) ? Optional.empty() : Optional.of(AlertSeverity.valueOf(name));
    }

    // pm25, pm10, category, pm25Threshold, pm10Threshold, severity
    @ParameterizedTest(name = "pm25={0} pm10={1} {2} thresholds {3}/{4} -> {5}")
    @CsvSource({
            // Default thresholds are the start of UNHEALTHY.
            "55.4, 254.9, UNHEALTHY_SENSITIVE, 55.5, 255.0, NONE",
            "55.5, 100.0, UNHEALTHY,           55.5, 255.0, WARNING",
            "20.0, 255.0, UNHEALTHY,           55.5, 255.0, WARNING",
            "130.0, 100.0, VERY_UNHEALTHY,     55.5, 255.0, CRITICAL",
            "230.0, 430.0, HAZARDOUS,          55.5, 255.0, CRITICAL",
            // Lowered thresholds: INFO below UNHEALTHY, including GOOD (thresholds.md as written).
            "40.0, 100.0, UNHEALTHY_SENSITIVE, 35.0, 255.0, INFO",
            "20.0, 100.0, MODERATE,            55.5, 90.0,  INFO",
            "8.0,  30.0,  GOOD,                5.0,  255.0, INFO",
            // Raised thresholds: an UNHEALTHY reading below them does not alert.
            "60.0, 100.0, UNHEALTHY,           80.0, 300.0, NONE",
            "8.0,  30.0,  GOOD,                55.5, 255.0, NONE",
    })
    void airSeverity(BigDecimal pm25, BigDecimal pm10, AirQualityCategory category,
                     BigDecimal pm25Threshold, BigDecimal pm10Threshold, String severity) {
        assertEquals(expected(severity),
                AlertRules.airSeverity(pm25, pm10, category, pm25Threshold, pm10Threshold));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"NORMAL,NONE", "CAUTION,WARNING", "NEEDS_FURTHER_TESTING,CRITICAL"})
    void waterSeverity(WaterLevel status, String severity) {
        assertEquals(expected(severity), AlertRules.waterSeverity(status));
    }
}
