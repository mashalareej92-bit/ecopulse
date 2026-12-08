package com.ecopulse.app.ui.air;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.AirReadingDto;

import java.util.List;

/** What the Air screen says about where its values come from (`source`: LIVE or SIMULATED). Plain Java. */
public final class AirSourceInfo {

    public enum Caption { LIVE, SIMULATED, NONE }

    /** What is on screen includes live values: the CC BY 4.0 attribution must be shown. */
    public final boolean hasLive;
    /** What is on screen includes simulated values. */
    public final boolean hasSimulated;
    /** The caption under the station name: the source of the current reading. */
    @NonNull public final Caption caption;

    private AirSourceInfo(@NonNull Caption caption, boolean hasLive, boolean hasSimulated) {
        this.caption = caption;
        this.hasLive = hasLive;
        this.hasSimulated = hasSimulated;
    }

    /** @param latest the current reading if shown, @param history the charted readings if shown */
    @NonNull
    public static AirSourceInfo of(@Nullable AirReadingDto latest, @Nullable List<AirReadingDto> history) {
        Caption caption = latest == null ? Caption.NONE : captionFor(latest.getSource());
        boolean live = caption == Caption.LIVE;
        boolean simulated = caption == Caption.SIMULATED;
        if (history != null) {
            for (AirReadingDto r : history) {
                live |= captionFor(r.getSource()) == Caption.LIVE;
                simulated |= captionFor(r.getSource()) == Caption.SIMULATED;
            }
        }
        return new AirSourceInfo(caption, live, simulated);
    }

    private static Caption captionFor(@Nullable String source) {
        if ("LIVE".equals(source)) return Caption.LIVE;
        if ("SIMULATED".equals(source)) return Caption.SIMULATED;
        return Caption.NONE;
    }
}
