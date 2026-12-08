package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.HealthAdvice;
import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.water.WaterFlag;
import com.ecopulse.water.WaterLevel;

import java.math.BigDecimal;
import java.util.List;

/**
 * Title and message of an alert. L1 has no station field, so the title names the station.
 * Both are cut to the column sizes of the alert table (V1).
 */
final class AlertText {

    private static final int TITLE_MAX = 120;
    private static final int MESSAGE_MAX = 500;

    private AlertText() {
    }

    static String airTitle(AirReading reading) {
        return cut("Air quality at " + reading.getStation().getName() + ": " + label(reading.getCategory()), TITLE_MAX);
    }

    static String airMessage(AirReading reading, BigDecimal pm25Threshold, BigDecimal pm10Threshold) {
        return cut("PM2.5 " + reading.getPm25() + " µg/m³, PM10 " + reading.getPm10() + " µg/m³ (your alert levels: "
                + pm25Threshold + " and " + pm10Threshold + "). "
                + String.join(" ", HealthAdvice.forCategory(reading.getCategory()))
                + (EnvironmentalReading.SOURCE_LIVE.equals(reading.getSource())
                        ? " Modelled value (CAMS via Open-Meteo)." : " Simulated reading."), MESSAGE_MAX);
    }

    static String waterTitle(String stationName, WaterLevel status) {
        return cut("Water quality at " + stationName + ": " + label(status), TITLE_MAX);
    }

    /** One sentence group per parameter that is not NORMAL. */
    static String waterMessage(List<WaterFlag> flags) {
        StringBuilder text = new StringBuilder();
        for (WaterFlag flag : flags) {
            if (flag.level() == WaterLevel.NORMAL) {
                continue;
            }
            text.append(switch (flag.parameter()) {
                case PH -> "pH " + flag.value();
                case TDS -> "TDS " + flag.value() + " mg/L";
                case TURBIDITY -> "Turbidity " + flag.value() + " NTU";
            }).append(": ").append(flag.note()).append(' ');
        }
        return cut(text.append("Simulated indicator, not a laboratory test.").toString(), MESSAGE_MAX);
    }

    private static String label(AirQualityCategory category) {
        return switch (category) {
            case GOOD -> "Good";
            case MODERATE -> "Moderate";
            case UNHEALTHY_SENSITIVE -> "Unhealthy for sensitive groups";
            case UNHEALTHY -> "Unhealthy";
            case VERY_UNHEALTHY -> "Very unhealthy";
            case HAZARDOUS -> "Hazardous";
        };
    }

    private static String label(WaterLevel level) {
        return switch (level) {
            case NORMAL -> "Normal";
            case CAUTION -> "Caution";
            case NEEDS_FURTHER_TESTING -> "Needs further testing";
        };
    }

    private static String cut(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }
}
