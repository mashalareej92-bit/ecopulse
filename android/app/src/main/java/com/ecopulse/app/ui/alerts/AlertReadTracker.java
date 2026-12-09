package com.ecopulse.app.ui.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.AlertDto;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which alerts the user has marked as read on this screen, on top of what the server says (the `read` field
 * of L1). A tap shows the alert as read at once; if the call fails it is taken back. Plain Java, unit tested.
 */
public final class AlertReadTracker {

    private final Set<Long> locallyRead = new HashSet<>();

    /** An alert is unread when neither the server nor this screen has it as read. */
    public static boolean isUnread(@NonNull AlertDto alert, @NonNull Set<Long> locallyRead) {
        return !alert.isRead() && !locallyRead.contains(alert.getId());
    }

    public boolean isUnread(@NonNull AlertDto alert) {
        return isUnread(alert, locallyRead);
    }

    /** @return true if the alert was unread, so a call to the server is needed */
    public boolean markRead(@NonNull AlertDto alert) {
        return isUnread(alert) && locallyRead.add(alert.getId());
    }

    /** Marks every unread alert of the list; returns their ids (empty if there was nothing to mark). */
    @NonNull
    public List<Long> markAllRead(@Nullable List<AlertDto> alerts) {
        List<Long> marked = new ArrayList<>();
        if (alerts == null) return marked;
        for (AlertDto alert : alerts) {
            if (markRead(alert)) marked.add(alert.getId());
        }
        return marked;
    }

    /** Takes back markings whose call failed. */
    public void revert(@NonNull Collection<Long> ids) {
        locallyRead.removeAll(ids);
    }

    /** After a reload: ids the server now reports as read no longer need remembering. */
    public void sync(@Nullable List<AlertDto> alerts) {
        if (alerts == null) return;
        for (AlertDto alert : alerts) {
            if (alert.isRead()) locallyRead.remove(alert.getId());
        }
    }

    public int unreadCount(@Nullable List<AlertDto> alerts) {
        int count = 0;
        if (alerts != null) {
            for (AlertDto alert : alerts) {
                if (isUnread(alert)) count++;
            }
        }
        return count;
    }

    /** A copy, safe to hand to the UI. */
    @NonNull
    public Set<Long> snapshot() {
        return Collections.unmodifiableSet(new HashSet<>(locallyRead));
    }
}
