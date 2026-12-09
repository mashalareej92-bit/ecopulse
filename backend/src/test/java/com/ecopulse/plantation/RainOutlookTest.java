package com.ecopulse.plantation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The 7-day rain thresholds: >= 10 mm WET, < 2 mm DRY, otherwise MODERATE. */
class RainOutlookTest {

    @ParameterizedTest(name = "{0} mm -> {1}")
    @CsvSource({
            "0, DRY",
            "0.00, DRY",
            "1.99, DRY",
            "2, MODERATE",       // lower boundary is MODERATE
            "2.00, MODERATE",
            "2.01, MODERATE",
            "9.99, MODERATE",
            "10, WET",           // upper boundary is WET
            "10.00, WET",
            "10.01, WET",
            "150.5, WET"})
    void classifiesTheSevenDayTotal(String totalMm, RainOutlook.Level expected) {
        RainOutlook outlook = RainOutlook.of(new BigDecimal(totalMm));

        assertEquals(expected, outlook.level());
        assertEquals(new BigDecimal(totalMm), outlook.totalRainMm7d());
    }

    @Test
    void namedConstantsMatchTheContract() {
        assertEquals(0, BigDecimal.TEN.compareTo(RainOutlook.WET_MIN_MM));
        assertEquals(0, new BigDecimal("2").compareTo(RainOutlook.DRY_BELOW_MM));
        assertEquals(7, RainOutlook.FORECAST_DAYS);
    }
}
