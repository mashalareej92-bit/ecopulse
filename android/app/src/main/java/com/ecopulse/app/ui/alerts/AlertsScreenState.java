package com.ecopulse.app.ui.alerts;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.ui.common.UiState;

/**
 * What the Alerts screen shows for the L1 load and the last page that arrived. A list already on screen
 * stays there while refreshing or if the refresh fails. Plain Java, unit tested.
 */
public final class AlertsScreenState {

    public enum View { LOADING, LIST, EMPTY, ERROR }

    @NonNull public final View view;
    /** The page to list; null unless view is LIST. */
    @Nullable public final AlertPageDto page;
    /** A reload is running over a list or the empty message. */
    public final boolean refreshing;
    /** Full-screen error text (view ERROR). */
    @Nullable public final String errorText;
    /** A reload failed but the old content is still shown: say so in a Snackbar. */
    @Nullable public final String refreshErrorText;

    private AlertsScreenState(@NonNull View view, @Nullable AlertPageDto page, boolean refreshing,
                              @Nullable String errorText, @Nullable String refreshErrorText) {
        this.view = view;
        this.page = page;
        this.refreshing = refreshing;
        this.errorText = errorText;
        this.refreshErrorText = refreshErrorText;
    }

    @NonNull
    public static AlertsScreenState of(@Nullable UiState<AlertPageDto> state, @Nullable AlertPageDto last) {
        if (state == null || state.getStatus() == UiState.Status.LOADING) {
            return last == null
                    ? new AlertsScreenState(View.LOADING, null, false, null, null)
                    : shown(last, true, null);
        }
        if (state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            return shown(state.getData(), false, null);
        }
        // ERROR, or a 200 without a body.
        AppError error = state.getError();
        String text = error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN;
        return last == null
                ? new AlertsScreenState(View.ERROR, null, false, text, null)
                : shown(last, false, text);
    }

    private static AlertsScreenState shown(AlertPageDto page, boolean refreshing, String refreshError) {
        boolean empty = page.getItems().isEmpty();
        return new AlertsScreenState(empty ? View.EMPTY : View.LIST, empty ? null : page,
                refreshing, null, refreshError);
    }

    /** The water disclaimer (docs/thresholds.md) is shown whenever a water alert is listed. */
    public boolean hasWaterAlert() {
        if (page == null) return false;
        for (AlertDto a : page.getItems()) {
            if ("WATER".equals(a.getAlertType())) return true;
        }
        return false;
    }

    /** There are older alerts than the ones listed. */
    public boolean isTruncated() {
        return page != null && page.getTotalItems() > page.getItems().size();
    }
}
