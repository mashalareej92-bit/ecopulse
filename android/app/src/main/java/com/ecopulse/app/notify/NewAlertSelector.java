package com.ecopulse.app.notify;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.AlertDto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Decides which alerts are new since the last check, and what to post for them. Plain Java, unit tested.
 * "New" means a higher id than the last one notified: ids only ever grow, unlike creation times, which are the
 * time of the reading behind the alert.
 */
public final class NewAlertSelector {

    /** Nothing stored yet. */
    public static final long NO_BASELINE = -1;
    /** More new alerts than this become one summary notification. */
    public static final int MAX_SEPARATE = 3;

    /** What to post, and the id to store afterwards. */
    public static final class Plan {
        /** Alerts to post one by one, oldest first. Empty when there is a summary instead, or nothing new. */
        @NonNull public final List<AlertDto> separate;
        /** All new alerts, oldest first. */
        @NonNull public final List<AlertDto> all;
        /** The highest alert id seen (or the old baseline): store it, whether or not anything was posted. */
        public final long newBaseline;

        private Plan(List<AlertDto> separate, List<AlertDto> all, long newBaseline) {
            this.separate = separate;
            this.all = all;
            this.newBaseline = newBaseline;
        }

        /** More than MAX_SEPARATE new alerts: one summary notification. */
        public boolean isSummary() {
            return all.size() > MAX_SEPARATE;
        }

        public boolean isEmpty() {
            return all.isEmpty();
        }
    }

    private NewAlertSelector() { }

    /**
     * @param fetched        alerts from the server in any order; may be null or empty
     * @param lastNotifiedId the stored baseline, or NO_BASELINE on the very first check. The first check posts
     *                       nothing and only records the baseline, so installing the app does not bring a
     *                       burst of old alerts.
     */
    @NonNull
    public static Plan select(@Nullable List<AlertDto> fetched, long lastNotifiedId) {
        List<AlertDto> items = fetched == null ? Collections.<AlertDto>emptyList() : fetched;
        long highest = Math.max(lastNotifiedId, 0);
        for (AlertDto alert : items) highest = Math.max(highest, alert.getId());

        if (lastNotifiedId == NO_BASELINE) {
            return new Plan(Collections.<AlertDto>emptyList(), Collections.<AlertDto>emptyList(), highest);
        }
        List<AlertDto> fresh = new ArrayList<>();
        for (AlertDto alert : items) {
            if (alert.getId() > lastNotifiedId) fresh.add(alert);
        }
        Collections.sort(fresh, Comparator.comparingLong(AlertDto::getId));
        List<AlertDto> separate = fresh.size() > MAX_SEPARATE ? Collections.<AlertDto>emptyList() : fresh;
        return new Plan(separate, fresh, highest);
    }
}
