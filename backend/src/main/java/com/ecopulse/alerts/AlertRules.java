package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.water.WaterLevel;

import java.math.BigDecimal;
import java.util.Optional;

/** The alert conditions and severities of docs/thresholds.md ("Air alert rule", "Water alert rule"). */
public final class AlertRules {

    private AlertRules() {
    }

    /**
     * An air alert is due when pm25 >= the user's PM2.5 threshold or pm10 >= the PM10 threshold.
     * Empty when neither is reached. Below UNHEALTHY (the user lowered a threshold) the severity is INFO.
     */
    public static Optional<AlertSeverity> airSeverity(BigDecimal pm25, BigDecimal pm10, AirQualityCategory category,
                                                      BigDecimal pm25Threshold, BigDecimal pm10Threshold) {
        if (pm25.compareTo(pm25Threshold) < 0 && pm10.compareTo(pm10Threshold) < 0) {
            return Optional.empty();
        }
        return Optional.of(switch (category) {
            case VERY_UNHEALTHY, HAZARDOUS -> AlertSeverity.CRITICAL;
            case UNHEALTHY -> AlertSeverity.WARNING;
            case GOOD, MODERATE, UNHEALTHY_SENSITIVE -> AlertSeverity.INFO;
        });
    }

    /** CAUTION -> WARNING, NEEDS_FURTHER_TESTING -> CRITICAL; a NORMAL reading never alerts. */
    public static Optional<AlertSeverity> waterSeverity(WaterLevel status) {
        return switch (status) {
            case NORMAL -> Optional.empty();
            case CAUTION -> Optional.of(AlertSeverity.WARNING);
            case NEEDS_FURTHER_TESTING -> Optional.of(AlertSeverity.CRITICAL);
        };
    }
}
