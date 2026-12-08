package com.ecopulse.app.ui.plantation;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Labels and formatting of the Plantation screens. Plain Java, unit tested. */
public final class PlantationFormat {

    /** API values; same order as R.array.plantation_water_need_labels. */
    public static final List<String> WATER_NEEDS = Collections.unmodifiableList(Arrays.asList(
            "LOW", "MEDIUM", "HIGH"));

    private PlantationFormat() { }

    /** Label from R.array.plantation_water_need_labels; the raw value (or "") if it is unknown. */
    @NonNull
    public static String waterNeed(@Nullable String value, @NonNull String[] labels) {
        int i = value == null ? -1 : WATER_NEEDS.indexOf(value);
        if (i >= 0 && i < labels.length) return labels[i];
        return value == null ? "" : value;
    }

    /** "Neem · نیم", or only the common name without an Urdu one. */
    @NonNull
    public static String title(@Nullable String commonName, @Nullable String urduName) {
        String name = commonName == null ? "" : commonName;
        if (urduName == null || urduName.trim().isEmpty()) return name;
        // The marks keep the right-to-left Urdu word from reordering the line around it.
        return name + " · ⁨" + urduName.trim() + "⁩";
    }

    /** "15 Mar 2026". */
    @NonNull
    public static String date(@NonNull LocalDate date, @NonNull Locale locale) {
        return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale));
    }
}
