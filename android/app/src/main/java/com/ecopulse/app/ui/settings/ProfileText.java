package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

/** Small text helpers of the My Area profile card. Plain Java, unit tested. */
public final class ProfileText {

    private ProfileText() { }

    /** "Mashal Areej" gives "MA", "mashal" gives "M"; null when there is no usable name (show the leaf). */
    @Nullable
    public static String initials(@Nullable String displayName) {
        if (displayName == null) return null;
        StringBuilder out = new StringBuilder();
        for (String part : displayName.trim().split("\\s+")) {
            if (part.isEmpty()) continue;
            int first = part.codePointAt(0);
            if (!Character.isLetterOrDigit(first)) continue;
            out.appendCodePoint(Character.toUpperCase(first));
            if (out.codePointCount(0, out.length()) == 2) break;
        }
        return out.length() == 0 ? null : out.toString().toUpperCase(Locale.ROOT);
    }

    /** "3f2b6a1c-...-9d" gives "3f2b...9d": enough to recognise, not enough to copy by eye. */
    @NonNull
    public static String shortDeviceId(@Nullable String deviceId) {
        if (deviceId == null) return "";
        String id = deviceId.trim();
        if (id.length() <= 8) return id;
        return id.substring(0, 4) + "..." + id.substring(id.length() - 2);
    }
}
