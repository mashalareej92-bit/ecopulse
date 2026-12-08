package com.ecopulse.app.ui.alerts;

import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.UnreadCountDto;
import com.ecopulse.app.ui.common.UiState;

/** The unread-count badge on the Home Alerts card (L2). Plain Java, unit tested. */
public final class AlertBadge {

    private static final long MAX_SHOWN = 99;

    private AlertBadge() { }

    /** The badge text, or null to hide it: nothing unread, not loaded, or L2 failed. */
    @Nullable
    public static String text(@Nullable UiState<UnreadCountDto> state) {
        if (state == null || state.getStatus() != UiState.Status.SUCCESS || state.getData() == null) return null;
        long count = state.getData().getCount();
        if (count <= 0) return null;
        return count > MAX_SHOWN ? MAX_SHOWN + "+" : Long.toString(count);
    }
}
