package com.ecopulse.app.ui.common;

import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.StationDto;

import java.util.List;

/** Which station the Air and Water screens show. Plain Java, unit tested. */
public final class StationSelection {

    /** No station (the list is empty). */
    public static final long NONE = -1L;

    private StationSelection() { }

    /** The preferred station if it is in the list (e.g. kept after a rotation), else the first, else NONE. */
    public static long pick(@Nullable List<StationDto> stations, long preferredId) {
        if (stations == null || stations.isEmpty()) return NONE;
        if (indexOf(stations, preferredId) >= 0) return preferredId;
        return stations.get(0).getId();
    }

    /** Position of the station in the list, or -1. */
    public static int indexOf(@Nullable List<StationDto> stations, long id) {
        if (stations == null) return -1;
        for (int i = 0; i < stations.size(); i++) {
            if (stations.get(i).getId() == id) return i;
        }
        return -1;
    }
}
