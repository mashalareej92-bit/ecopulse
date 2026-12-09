package com.ecopulse.app.ui.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;
import com.ecopulse.app.ui.common.PakistanTime;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * An alert's age for the list: "Just now", "5 min ago", "3 h ago", "Yesterday", then a date ("8 Dec 2026").
 * "Yesterday" and the date are calendar days in Pakistan time. Plain Java, unit tested.
 */
public final class RelativeTime {

    /** Items, in this order: just now, minutes ("%1$d"), hours ("%1$d"), yesterday (strings_advice.xml). */
    public static final int LABELS_ARRAY = R.array.alert_relative_time;
    static final int JUST_NOW = 0;
    static final int MINUTES = 1;
    static final int HOURS = 2;
    static final int YESTERDAY = 3;
    static final int LABEL_COUNT = 4;

    /** Older than yesterday, e.g. "8 Dec 2026". */
    public static final String DATE = "d MMM yyyy";

    private RelativeTime() { }

    /**
     * The label for an ISO-8601 UTC timestamp, seen at {@code now}; null if it is missing or unreadable.
     * A time in the future (device clock behind the server) counts as just now.
     */
    @Nullable
    public static String format(@Nullable String isoUtc, @NonNull Instant now, @NonNull String[] labels,
                                @NonNull Locale locale) {
        if (isoUtc == null || labels.length < LABEL_COUNT) return null;
        Instant then;
        try {
            then = Instant.parse(isoUtc);
        } catch (DateTimeParseException e) {
            return null;
        }
        Duration age = Duration.between(then, now);
        if (age.compareTo(Duration.ofMinutes(1)) < 0) return labels[JUST_NOW];
        if (age.compareTo(Duration.ofHours(1)) < 0) {
            return String.format(locale, labels[MINUTES], age.toMinutes());
        }
        if (age.compareTo(Duration.ofDays(1)) < 0) return String.format(locale, labels[HOURS], age.toHours());

        LocalDate day = then.atZone(PakistanTime.ZONE).toLocalDate();
        LocalDate today = now.atZone(PakistanTime.ZONE).toLocalDate();
        if (day.equals(today.minusDays(1))) return labels[YESTERDAY];
        return day.format(DateTimeFormatter.ofPattern(DATE, locale));
    }
}
