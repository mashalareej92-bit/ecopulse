package com.ecopulse.app.notify;

import androidx.annotation.Nullable;

/**
 * How loud an alert notification is. Android fixes importance per channel, so there is one channel for each
 * level. Plain Java, unit tested.
 */
public enum AlertNotificationStyle {
    /** INFO, and anything unknown: shown, no pop-up. */
    NORMAL,
    /** WARNING and CRITICAL: pop-up. */
    URGENT;

    public static AlertNotificationStyle forSeverity(@Nullable String severity) {
        return "WARNING".equals(severity) || "CRITICAL".equals(severity) ? URGENT : NORMAL;
    }

    /** The loudest of several alerts' severities. */
    public static AlertNotificationStyle loudest(Iterable<String> severities) {
        for (String severity : severities) {
            if (forSeverity(severity) == URGENT) return URGENT;
        }
        return NORMAL;
    }
}
