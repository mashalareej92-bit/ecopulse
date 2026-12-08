package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Formats the API's UTC timestamps in Pakistan time (contract: Android converts to PKT). Plain Java. */
public final class PakistanTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Karachi");
    /** e.g. "8 Dec 2026, 1:32 PM". */
    public static final String DATE_TIME = "d MMM yyyy, h:mm a";

    private PakistanTime() { }

    /** ISO-8601 UTC ("2026-12-08T08:32:48.634504Z") in PKT with the pattern; null if missing or unreadable. */
    @Nullable
    public static String format(@Nullable String isoUtc, @NonNull String pattern, @NonNull Locale locale) {
        if (isoUtc == null) return null;
        try {
            return Instant.parse(isoUtc).atZone(ZONE).format(DateTimeFormatter.ofPattern(pattern, locale));
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
