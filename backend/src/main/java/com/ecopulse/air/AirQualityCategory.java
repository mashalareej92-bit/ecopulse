package com.ecopulse.air;

/**
 * US EPA AQI categories (docs/thresholds.md section 1).
 * Declared from best to worst: the classifier relies on this order to pick the worse of PM2.5 and PM10.
 */
public enum AirQualityCategory {
    GOOD,
    MODERATE,
    UNHEALTHY_SENSITIVE,
    UNHEALTHY,
    VERY_UNHEALTHY,
    HAZARDOUS;

    public AirQualityCategory worse(AirQualityCategory other) {
        return (other.ordinal() > this.ordinal()) ? other : this;
    }
}
