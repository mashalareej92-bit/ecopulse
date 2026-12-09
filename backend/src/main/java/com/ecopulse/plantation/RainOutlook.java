package com.ecopulse.plantation;

import java.math.BigDecimal;

/**
 * P2's optional rainOutlook: how much rain is forecast for the user's home station over the next 7 days.
 * Plain Java, so the thresholds are easy to unit-test.
 */
public record RainOutlook(Level level, BigDecimal totalRainMm7d) {

    /** Days of forecast the outlook covers. */
    public static final int FORECAST_DAYS = 7;
    /** At or above this total the week is WET. */
    static final BigDecimal WET_MIN_MM = new BigDecimal("10");
    /** Below this total the week is DRY. */
    static final BigDecimal DRY_BELOW_MM = new BigDecimal("2");

    public enum Level { WET, MODERATE, DRY }

    /** Total expected rain (mm) over the next 7 days: >= 10 WET, < 2 DRY, otherwise MODERATE. */
    public static RainOutlook of(BigDecimal totalRainMm7d) {
        Level level;
        if (totalRainMm7d.compareTo(WET_MIN_MM) >= 0) {
            level = Level.WET;
        } else if (totalRainMm7d.compareTo(DRY_BELOW_MM) < 0) {
            level = Level.DRY;
        } else {
            level = Level.MODERATE;
        }
        return new RainOutlook(level, totalRainMm7d);
    }
}
