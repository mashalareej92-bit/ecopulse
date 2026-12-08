package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Report category API values (contract M1) and their position in the dropdown /
 * R.array.report_category_labels. Plain Java, so it is unit-tested on the JVM; the labels
 * themselves stay in strings.xml and are passed in.
 */
public final class ReportCategoryLabels {

    /** Contract order; R.array.report_category_labels must list its labels in the same order. */
    public static final List<String> CODES = Collections.unmodifiableList(Arrays.asList(
            "SMOKE", "WASTE_BURNING", "GARBAGE_DUMPING", "WATER_POLLUTION", "INDUSTRIAL", "OTHER"));

    public static final String OTHER = "OTHER";

    private ReportCategoryLabels() { }

    /** Dropdown position of an API value, or -1 if unknown. */
    public static int indexOf(@Nullable String code) {
        return code == null ? -1 : CODES.indexOf(code);
    }

    /** API value for a dropdown position, or null if the position is out of range. */
    @Nullable
    public static String codeAt(int position) {
        return (position >= 0 && position < CODES.size()) ? CODES.get(position) : null;
    }

    /**
     * Readable label for an API value. A value this app version does not know yet is shown
     * readably ("NEW_KIND" -> "New kind") instead of crashing; null or blank shows the "Other" label.
     */
    @NonNull
    public static String label(@Nullable String code, @NonNull String[] labels) {
        if (code == null || code.trim().isEmpty()) {
            return labelAt(CODES.indexOf(OTHER), labels, OTHER);
        }
        int index = indexOf(code);
        return index >= 0 ? labelAt(index, labels, code) : humanize(code);
    }

    private static String labelAt(int index, String[] labels, String code) {
        return (index >= 0 && index < labels.length) ? labels[index] : humanize(code);
    }

    /** "WATER_POLLUTION" -> "Water pollution". */
    @NonNull
    static String humanize(@NonNull String code) {
        String words = code.trim().replace('_', ' ').toLowerCase(Locale.ROOT);
        return words.isEmpty() ? code : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
