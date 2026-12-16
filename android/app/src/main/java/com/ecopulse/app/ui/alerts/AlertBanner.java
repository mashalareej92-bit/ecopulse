package com.ecopulse.app.ui.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.ui.common.UiState;

import java.util.List;
import java.util.Set;

/**
 * Which alert the banner on Home, or the strip on the Air and Water screens, shows. The most severe unread alert
 * wins; among equals the newest (the list is newest first). The banner never blocks a screen: with no page, an
 * error or nothing unread there is no banner. Plain Java, unit tested.
 */
public final class AlertBanner {

    public static final String TYPE_AIR = "AIR";
    public static final String TYPE_WATER = "WATER";

    private static final int MAX_SHOWN = 99;

    /** The alert to show and how many unread alerts the banner stands for. */
    public final AlertDto alert;
    public final int unread;

    private AlertBanner(@NonNull AlertDto alert, int unread) {
        this.alert = alert;
        this.unread = unread;
    }

    /**
     * @param state       the alerts state; null or ERROR means no banner (LOADING keeps showing the last page)
     * @param page        the last page that loaded
     * @param locallyRead alerts marked as read on this screen
     * @param type        AIR or WATER to show only those (needs {@code stationName}); null for every alert
     * @param stationName the selected station; only alerts that name it count. Ignored when type is null.
     * @return the banner, or null to show nothing
     */
    @Nullable
    public static AlertBanner of(@Nullable UiState<AlertPageDto> state, @Nullable AlertPageDto page,
                                 @NonNull Set<Long> locallyRead, @Nullable String type,
                                 @Nullable String stationName) {
        if (state == null || state.getStatus() == UiState.Status.ERROR || page == null) return null;
        if (type != null && (stationName == null || stationName.isEmpty())) return null;
        List<AlertDto> items = page.getItems();
        AlertDto best = null;
        int count = 0;
        for (AlertDto alert : items) {
            if (!AlertReadTracker.isUnread(alert, locallyRead)) continue;
            if (type != null && !(type.equals(alert.getAlertType()) && namesStation(alert.getTitle(), stationName))) {
                continue;
            }
            count++;
            if (best == null || rank(alert.getSeverity()) > rank(best.getSeverity())) best = alert;
        }
        return best == null ? null : new AlertBanner(best, count);
    }

    /** L1 has no station field; the title reads "Air quality at NAME: Label" (backend AlertText). */
    static boolean namesStation(@Nullable String title, @NonNull String stationName) {
        return title != null && title.contains(" at " + stationName + ":");
    }

    /** INFO 0, WARNING 1, CRITICAL 2; anything unknown is below them. */
    static int rank(@Nullable String severity) {
        return severity == null ? -1 : AlertSeverityStyle.SEVERITIES.indexOf(severity);
    }

    /** WARNING and CRITICAL get the stronger treatment. */
    public boolean isStrong() {
        return rank(alert.getSeverity()) >= 1;
    }

    /** "3", or "99+" past 99. */
    @NonNull
    public static String countText(int count) {
        return count > MAX_SHOWN ? MAX_SHOWN + "+" : Integer.toString(count);
    }
}
