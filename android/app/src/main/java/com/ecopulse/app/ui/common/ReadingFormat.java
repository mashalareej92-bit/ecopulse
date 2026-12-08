package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Number, list and chart formatting shared by the Air and Water screens. Plain Java, unit tested. */
public final class ReadingFormat {

    /** x-axis labels of the 24 h charts, e.g. "1:32 PM" (Pakistan time). */
    public static final String CHART_TIME = "h:mm a";
    private static final String BULLET = "• ";

    private ReadingFormat() { }

    public static String oneDecimal(double value, @NonNull Locale locale) {
        return String.format(locale, "%.1f", value);
    }

    public static String wholeNumber(double value, @NonNull Locale locale) {
        return String.format(locale, "%.0f", value);
    }

    /** Sentences as a bullet list, one per line; blank ones are skipped. Empty string for none. */
    public static String bullets(@Nullable List<String> sentences) {
        if (sentences == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String s : sentences) {
            if (s == null || s.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(BULLET).append(s.trim());
        }
        return sb.toString();
    }

    /** One value per reading, in the same order. */
    public static <T> float[] values(@NonNull List<T> readings, @NonNull ToDoubleFunction<T> value) {
        float[] out = new float[readings.size()];
        for (int i = 0; i < out.length; i++) out[i] = (float) value.applyAsDouble(readings.get(i));
        return out;
    }

    /**
     * x-axis labels for a chart of the readings: the first, middle and last reading's time in PKT, other
     * positions empty, so long histories do not crowd the axis. Unreadable times become "".
     */
    public static <T> List<String> timeLabels(@NonNull List<T> readings, @NonNull Function<T, String> isoUtc,
                                              @NonNull Locale locale) {
        int n = readings.size();
        List<String> labels = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            boolean shown = i == 0 || i == n - 1 || i == (n - 1) / 2;
            String text = shown ? PakistanTime.format(isoUtc.apply(readings.get(i)), CHART_TIME, locale) : null;
            labels.add(text == null ? "" : text);
        }
        return labels;
    }

    /** Smallest and largest of all values, or {NaN, NaN} when there are none. */
    public static float[] range(@NonNull float[]... series) {
        float min = Float.NaN;
        float max = Float.NaN;
        for (float[] values : series) {
            for (float v : values) {
                if (Float.isNaN(v) || Float.isInfinite(v)) continue;
                if (Float.isNaN(min) || v < min) min = v;
                if (Float.isNaN(max) || v > max) max = v;
            }
        }
        return new float[]{min, max};
    }
}
