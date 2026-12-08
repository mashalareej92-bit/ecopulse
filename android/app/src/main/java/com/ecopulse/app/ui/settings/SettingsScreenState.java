package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.UiState;

import java.util.List;

/** What the Settings screen shows while loading the profile (U1) and the stations (S1). Plain Java. */
public final class SettingsScreenState {

    public enum View { LOADING, FORM, ERROR, NO_STATIONS }

    @NonNull public final View view;
    @Nullable public final String errorText;

    private SettingsScreenState(@NonNull View view, @Nullable String errorText) {
        this.view = view;
        this.errorText = errorText;
    }

    /**
     * @param formReady the form was already filled from an earlier load; it stays on screen then,
     *                  so nothing typed is lost
     */
    @NonNull
    public static SettingsScreenState of(@Nullable UiState<UserDto> user,
                                         @Nullable UiState<List<StationDto>> stations, boolean formReady) {
        if (formReady) return new SettingsScreenState(View.FORM, null);
        // An error in either load is shown at once, without waiting for the other.
        if (failed(user)) return error(user.getError());
        if (failed(stations)) return error(stations.getError());
        if (!succeeded(user) || !succeeded(stations)) return new SettingsScreenState(View.LOADING, null);
        if (user.getData() == null) return error(null);
        List<StationDto> list = stations.getData();
        if (list == null || list.isEmpty()) return new SettingsScreenState(View.NO_STATIONS, null);
        return new SettingsScreenState(View.FORM, null);
    }

    private static boolean failed(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.ERROR;
    }

    private static boolean succeeded(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.SUCCESS;
    }

    private static SettingsScreenState error(@Nullable AppError error) {
        return new SettingsScreenState(View.ERROR, error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN);
    }
}
