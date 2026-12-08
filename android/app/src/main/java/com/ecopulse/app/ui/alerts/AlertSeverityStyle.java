package com.ecopulse.app.ui.alerts;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Label and chip colour of each alert `severity`. Plain Java, unit tested. */
public final class AlertSeverityStyle {

    /** API values, mildest first; same order as R.array.alert_severity_labels. */
    public static final List<String> SEVERITIES = Collections.unmodifiableList(Arrays.asList(
            "INFO", "WARNING", "CRITICAL"));

    private static final int[] COLORS = {R.color.alert_info, R.color.alert_warning, R.color.alert_critical};
    private static final int[] TEXT_COLORS = {R.color.white, R.color.black, R.color.white};

    private AlertSeverityStyle() { }

    private static int index(@Nullable String severity) {
        return severity == null ? -1 : SEVERITIES.indexOf(severity);
    }

    /** Label from R.array.alert_severity_labels; the raw value (or "") if it is unknown. */
    @NonNull
    public static String label(@Nullable String severity, @NonNull String[] labels) {
        int i = index(severity);
        if (i >= 0 && i < labels.length) return labels[i];
        return severity == null ? "" : severity;
    }

    @ColorRes
    public static int color(@Nullable String severity) {
        int i = index(severity);
        return i >= 0 ? COLORS[i] : R.color.eco_outline;
    }

    @ColorRes
    public static int textColor(@Nullable String severity) {
        int i = index(severity);
        return i >= 0 ? TEXT_COLORS[i] : R.color.white;
    }
}
