package com.ecopulse.app.ui.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.UiState;

/**
 * What the hero block of Home shows for the profile and the home station's latest air reading.
 * While reloading, what is already known stays on screen. Plain Java, unit tested.
 */
public final class HomeHero {

    public enum View { LOADING, PROMPT, READING, EMPTY, ERROR }

    @NonNull public final View view;
    /** Non-null for READING. */
    @Nullable public final AirReadingDto reading;
    /** Non-null for ERROR. */
    @Nullable public final String errorText;

    private HomeHero(@NonNull View view, @Nullable AirReadingDto reading, @Nullable String errorText) {
        this.view = view;
        this.reading = reading;
        this.errorText = errorText;
    }

    /**
     * @param user     the last profile that loaded, or null
     * @param userState the current profile load
     * @param latest   the latest-reading load
     * @param shown    the last reading that arrived, or null
     */
    @NonNull
    public static HomeHero of(@Nullable UserDto user, @Nullable UiState<UserDto> userState,
                              @Nullable UiState<AirReadingDto> latest, @Nullable AirReadingDto shown) {
        if (user == null) {
            return failed(userState) ? error(userState.getError()) : simple(View.LOADING);
        }
        if (user.getHomeStation() == null) return simple(View.PROMPT);
        long station = user.getHomeStation().getId();

        if (latest != null && latest.getStatus() == UiState.Status.SUCCESS && isFor(latest.getData(), station)) {
            return new HomeHero(View.READING, latest.getData(), null);
        }
        if (failed(latest) && latest.getError() != null && latest.getError().getHttpStatus() == 404) {
            return simple(View.EMPTY);
        }
        if (isFor(shown, station)) return new HomeHero(View.READING, shown, null);
        return failed(latest) ? error(latest.getError()) : simple(View.LOADING);
    }

    private static boolean isFor(@Nullable AirReadingDto reading, long stationId) {
        return reading != null && reading.getStation() != null && reading.getStation().getId() == stationId;
    }

    private static boolean failed(@Nullable UiState<?> state) {
        return state != null && state.getStatus() == UiState.Status.ERROR;
    }

    private static HomeHero simple(View view) {
        return new HomeHero(view, null, null);
    }

    private static HomeHero error(@Nullable AppError error) {
        return new HomeHero(View.ERROR, null, error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN);
    }
}
