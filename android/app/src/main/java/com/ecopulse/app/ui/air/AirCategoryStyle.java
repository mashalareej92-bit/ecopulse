package com.ecopulse.app.ui.air;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Label and colour of each air `category` (docs/thresholds.md section 1). Colours are the US EPA AQI colours.
 * Plain Java, unit tested.
 */
public final class AirCategoryStyle {

    /** API values, best to worst; same order as R.array.ui_air_category_labels. */
    public static final List<String> CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            "GOOD", "MODERATE", "UNHEALTHY_SENSITIVE", "UNHEALTHY", "VERY_UNHEALTHY", "HAZARDOUS"));

    private static final int[] COLORS = {
            R.color.aqi_good, R.color.aqi_moderate, R.color.aqi_unhealthy_sensitive,
            R.color.aqi_unhealthy, R.color.aqi_very_unhealthy, R.color.aqi_hazardous};
    /** Dark text on the light colours (green, yellow, orange), white on the dark ones. */
    private static final int[] TEXT_COLORS = {
            R.color.black, R.color.black, R.color.black, R.color.white, R.color.white, R.color.white};

    /** Advice text per category (res/values/strings_advice.xml), CATEGORIES order. Used with AirAdvice. */
    public static final int[] ADVICE_ARRAYS = {
            R.array.advice_air_good, R.array.advice_air_moderate, R.array.advice_air_unhealthy_sensitive,
            R.array.advice_air_unhealthy, R.array.advice_air_very_unhealthy, R.array.advice_air_hazardous};

    private AirCategoryStyle() { }

    /** Position in CATEGORIES, or -1 for null or an unknown value. */
    public static int index(@Nullable String category) {
        return category == null ? -1 : CATEGORIES.indexOf(category);
    }

    /** The label from R.array.ui_air_category_labels; the raw value (or "") if it is unknown. */
    @NonNull
    public static String label(@Nullable String category, @NonNull String[] labels) {
        int i = index(category);
        if (i >= 0 && i < labels.length) return labels[i];
        return category == null ? "" : category;
    }

    @ColorRes
    public static int color(@Nullable String category) {
        int i = index(category);
        return i >= 0 ? COLORS[i] : R.color.eco_outline;
    }

    @ColorRes
    public static int textColor(@Nullable String category) {
        int i = index(category);
        return i >= 0 ? TEXT_COLORS[i] : R.color.white;
    }
}
