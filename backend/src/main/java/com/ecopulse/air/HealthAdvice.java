package com.ecopulse.air;

import java.util.List;

/** The healthAdvice sentences for each category, word for word from docs/thresholds.md section 1. */
public final class HealthAdvice {

    private HealthAdvice() {
    }

    public static List<String> forCategory(AirQualityCategory category) {
        return switch (category) {
            case GOOD -> List.of(
                    "Air quality is satisfactory.",
                    "Enjoy outdoor activities.");
            case MODERATE -> List.of(
                    "Acceptable for most people.",
                    "Unusually sensitive people should consider limiting long outdoor exertion.");
            case UNHEALTHY_SENSITIVE -> List.of(
                    "Children, older adults and people with heart or lung conditions should reduce prolonged outdoor exertion.");
            case UNHEALTHY -> List.of(
                    "Everyone should reduce prolonged outdoor exertion.",
                    "Sensitive groups should stay indoors where possible.",
                    "Consider a mask outdoors.");
            case VERY_UNHEALTHY -> List.of(
                    "Avoid outdoor exertion.",
                    "Keep windows closed.",
                    "Sensitive groups should stay indoors.");
            case HAZARDOUS -> List.of(
                    "Stay indoors with windows closed.",
                    "Avoid all outdoor activity.",
                    "Wear a well-fitted mask if you must go out.");
        };
    }
}
