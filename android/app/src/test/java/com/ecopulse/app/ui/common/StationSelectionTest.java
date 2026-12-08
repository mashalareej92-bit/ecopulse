package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;

import com.ecopulse.app.network.dto.StationDto;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Plain JVM test: which station the Air and Water screens load. */
public class StationSelectionTest {

    private static final List<StationDto> STATIONS = new Gson().fromJson(
            "[{\"id\":3,\"name\":\"Karachi Station\"},{\"id\":1,\"name\":\"Islamabad Station\"},"
                    + "{\"id\":7,\"name\":\"Lahore Station\"}]",
            new TypeToken<List<StationDto>>() { }.getType());

    @Test
    public void preferredStationInTheList_isKept() {
        assertEquals(7L, StationSelection.pick(STATIONS, 7L));
    }

    @Test
    public void noPreferenceOrUnknownPreference_isTheFirstStation() {
        assertEquals(3L, StationSelection.pick(STATIONS, StationSelection.NONE));
        assertEquals(3L, StationSelection.pick(STATIONS, 99L));
    }

    @Test
    public void emptyOrMissingList_isNone() {
        assertEquals(StationSelection.NONE, StationSelection.pick(Collections.emptyList(), 1L));
        assertEquals(StationSelection.NONE, StationSelection.pick(null, 1L));
    }

    @Test
    public void indexOf_findsThePosition() {
        assertEquals(1, StationSelection.indexOf(STATIONS, 1L));
        assertEquals(-1, StationSelection.indexOf(STATIONS, 2L));
        assertEquals(-1, StationSelection.indexOf(null, 1L));
    }
}
