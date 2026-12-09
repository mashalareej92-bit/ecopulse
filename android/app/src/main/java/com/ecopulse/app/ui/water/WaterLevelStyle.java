package com.ecopulse.app.ui.water;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;
import com.ecopulse.app.network.dto.WaterReadingDto;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Labels and colours of water `status` / `flags[].level` and of `flags[].parameter`
 * (docs/thresholds.md section 2). Plain Java, unit tested.
 */
public final class WaterLevelStyle {

    /** API values, best to worst; same order as R.array.water_level_labels. */
    public static final List<String> LEVELS = Collections.unmodifiableList(Arrays.asList(
            "NORMAL", "CAUTION", "NEEDS_FURTHER_TESTING"));
    /** API values; same order as R.array.water_parameter_labels. */
    public static final List<String> PARAMETERS = Collections.unmodifiableList(Arrays.asList(
            "PH", "TDS", "TURBIDITY"));

    private static final int[] COLORS = {R.color.water_normal, R.color.water_caution, R.color.water_needs_testing};
    private static final int[] TEXT_COLORS = {R.color.white, R.color.black, R.color.white};

    /** Advice text per status (res/values/strings_advice.xml), LEVELS order. Used with WaterAdvice. */
    public static final int[] ADVICE_ARRAYS = {
            R.array.advice_water_normal, R.array.advice_water_caution, R.array.advice_water_needs_further_testing};

    private WaterLevelStyle() { }

    public static int levelIndex(@Nullable String level) {
        return level == null ? -1 : LEVELS.indexOf(level);
    }

    /** Label from R.array.water_level_labels; the raw value (or "") if it is unknown. */
    @NonNull
    public static String levelLabel(@Nullable String level, @NonNull String[] labels) {
        return pick(levelIndex(level), level, labels);
    }

    /** Label from R.array.water_parameter_labels; the raw value (or "") if it is unknown. */
    @NonNull
    public static String parameterLabel(@Nullable String parameter, @NonNull String[] labels) {
        return pick(parameter == null ? -1 : PARAMETERS.indexOf(parameter), parameter, labels);
    }

    @ColorRes
    public static int color(@Nullable String level) {
        int i = levelIndex(level);
        return i >= 0 ? COLORS[i] : R.color.eco_outline;
    }

    @ColorRes
    public static int textColor(@Nullable String level) {
        int i = levelIndex(level);
        return i >= 0 ? TEXT_COLORS[i] : R.color.white;
    }

    /** The flags[] entry for a parameter, or null if the reading has none. */
    @Nullable
    public static WaterReadingDto.Flag flagFor(@NonNull List<WaterReadingDto.Flag> flags, @NonNull String parameter) {
        for (WaterReadingDto.Flag f : flags) {
            if (parameter.equals(f.getParameter())) return f;
        }
        return null;
    }

    /** The reading's value of a parameter, for the chart. NaN for an unknown parameter. */
    public static double valueOf(@NonNull WaterReadingDto r, @NonNull String parameter) {
        switch (parameter) {
            case "PH": return r.getPh();
            case "TDS": return r.getTdsMgL();
            case "TURBIDITY": return r.getTurbidityNtu();
            default: return Double.NaN;
        }
    }

    @NonNull
    private static String pick(int i, @Nullable String raw, @NonNull String[] labels) {
        if (i >= 0 && i < labels.length) return labels[i];
        return raw == null ? "" : raw;
    }
}
