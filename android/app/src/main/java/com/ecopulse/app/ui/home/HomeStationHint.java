package com.ecopulse.app.ui.home;

import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.UiState;

/** Whether Home asks the user to choose a home station (without one there are no alerts). Plain Java. */
public final class HomeStationHint {

    private HomeStationHint() { }

    /**
     * True to show the hint, false to hide it, null to leave it as it is: while loading or after a failed
     * load the profile is unknown.
     */
    @Nullable
    public static Boolean visibility(@Nullable UiState<UserDto> state) {
        if (state == null || state.getStatus() != UiState.Status.SUCCESS || state.getData() == null) return null;
        return state.getData().getHomeStation() == null;
    }
}
