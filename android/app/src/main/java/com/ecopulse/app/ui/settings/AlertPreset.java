package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.math.BigDecimal;

/**
 * The three ways "My alerts" can be set: two presets that only fill the PM2.5 and PM10 levels, and Custom,
 * where the person types them. Plain Java, unit tested.
 */
public enum AlertPreset {

    /** For asthma, children or elderly people at home: alerts start earlier. */
    SENSITIVE("35.5", "155"),
    /** The defaults: where "Unhealthy" starts. */
    NORMAL("55.5", "255"),
    CUSTOM(null, null);

    @Nullable private final String pm25;
    @Nullable private final String pm10;

    AlertPreset(@Nullable String pm25, @Nullable String pm10) {
        this.pm25 = pm25;
        this.pm10 = pm10;
    }

    /** The text a preset puts in the PM2.5 field; null for Custom (the fields keep what they have). */
    @Nullable public String pm25() { return pm25; }
    @Nullable public String pm10() { return pm10; }

    /** The preset whose levels equal these (compared as numbers, so "55.50" is Normal); otherwise Custom. */
    @NonNull
    public static AlertPreset of(@Nullable String pm25Text, @Nullable String pm10Text) {
        BigDecimal a = number(pm25Text);
        BigDecimal b = number(pm10Text);
        if (a == null || b == null) return CUSTOM;
        for (AlertPreset preset : new AlertPreset[]{SENSITIVE, NORMAL}) {
            if (a.compareTo(new BigDecimal(preset.pm25)) == 0 && b.compareTo(new BigDecimal(preset.pm10)) == 0) {
                return preset;
            }
        }
        return CUSTOM;
    }

    @Nullable
    private static BigDecimal number(@Nullable String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
