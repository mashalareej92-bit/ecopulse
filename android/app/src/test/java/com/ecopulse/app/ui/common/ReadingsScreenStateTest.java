package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.StationDto;
import com.google.gson.Gson;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Plain JVM test: what the Air / Water screens show for each combination of loads. */
public class ReadingsScreenStateTest {

    private static final List<StationDto> ONE_STATION = Collections.singletonList(
            new Gson().fromJson("{\"id\":1,\"name\":\"Islamabad Station\"}", StationDto.class));
    private static final UiState<List<StationDto>> STATIONS_OK = UiState.success(ONE_STATION);
    private static final AppError NETWORK = new AppError(AppError.CODE_NETWORK, "No connection", 0, null);
    private static final AppError NOT_FOUND = new AppError("NOT_FOUND", "No readings", 404, null);
    private static final UiState<List<String>> HISTORY_ROWS = UiState.success(Collections.singletonList("r"));

    @Test
    public void stationsNotLoadedYet_isLoading_pickerOff_noChart() {
        for (UiState<List<StationDto>> s : Arrays2.of(null, UiState.<List<StationDto>>loading())) {
            ReadingsScreenState st = ReadingsScreenState.of(s, null, null);
            assertEquals(ReadingsScreenState.Main.LOADING, st.main);
            assertFalse(st.pickerEnabled);
            assertEquals(ReadingsScreenState.History.HIDDEN, st.history);
        }
    }

    @Test
    public void stationsFailed_isMessageWithTheErrorText() {
        ReadingsScreenState st = ReadingsScreenState.of(UiState.<List<StationDto>>error(NETWORK), null, null);
        assertEquals(ReadingsScreenState.Main.MESSAGE, st.main);
        assertEquals(ReadingsScreenState.Message.ERROR, st.message);
        assertEquals("No connection", st.errorText);
        assertFalse(st.pickerEnabled);
        assertEquals(ReadingsScreenState.History.HIDDEN, st.history);
    }

    @Test
    public void noStations_isTheEmptyMessage() {
        for (List<StationDto> list : Arrays2.of(Collections.<StationDto>emptyList(), null)) {
            ReadingsScreenState st = ReadingsScreenState.of(UiState.success(list), null, null);
            assertEquals(ReadingsScreenState.Main.MESSAGE, st.main);
            assertEquals(ReadingsScreenState.Message.NO_STATIONS, st.message);
            assertFalse(st.pickerEnabled);
        }
    }

    @Test
    public void latestLoading_pickerOn_historyLoading() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.loading(), UiState.<List<String>>loading());
        assertEquals(ReadingsScreenState.Main.LOADING, st.main);
        assertTrue(st.pickerEnabled);
        assertEquals(ReadingsScreenState.History.LOADING, st.history);
    }

    @Test
    public void latestAndHistoryLoaded_showsReadingAndChart() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.success("reading"), HISTORY_ROWS);
        assertEquals(ReadingsScreenState.Main.READING, st.main);
        assertEquals(ReadingsScreenState.Message.NONE, st.message);
        assertEquals(ReadingsScreenState.History.CHART, st.history);
        assertNull(st.historyErrorText);
    }

    @Test
    public void emptyHistory_isTheEmptyState() {
        for (List<String> rows : Arrays2.of(Collections.<String>emptyList(), null)) {
            ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.success("reading"), UiState.success(rows));
            assertEquals(ReadingsScreenState.History.EMPTY, st.history);
        }
    }

    @Test
    public void historyFailed_keepsTheReading_andGivesTheChartItsOwnError() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.success("reading"),
                UiState.<List<String>>error(NETWORK));
        assertEquals(ReadingsScreenState.Main.READING, st.main);
        assertEquals(ReadingsScreenState.History.ERROR, st.history);
        assertEquals("No connection", st.historyErrorText);
    }

    @Test
    public void latest404_isNoReadingsYet_andHidesTheChart() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.<String>error(NOT_FOUND),
                UiState.success(Collections.<String>emptyList()));
        assertEquals(ReadingsScreenState.Main.MESSAGE, st.main);
        assertEquals(ReadingsScreenState.Message.NO_READINGS, st.message);
        assertTrue("the user can still pick another station", st.pickerEnabled);
        assertEquals(ReadingsScreenState.History.HIDDEN, st.history);
    }

    @Test
    public void latestOtherError_isTheErrorText_andHidesTheChart() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.<String>error(NETWORK),
                UiState.<List<String>>error(NETWORK));
        assertEquals(ReadingsScreenState.Message.ERROR, st.message);
        assertEquals("No connection", st.errorText);
        assertEquals(ReadingsScreenState.History.HIDDEN, st.history);
    }

    @Test
    public void latestSuccessWithoutBody_isAnUnexpectedError() {
        ReadingsScreenState st = ReadingsScreenState.of(STATIONS_OK, UiState.<String>success(null), HISTORY_ROWS);
        assertEquals(ReadingsScreenState.Message.ERROR, st.message);
        assertEquals(ErrorParser.MSG_UNKNOWN, st.errorText);
    }

    /** Varargs list that allows null items. */
    private static final class Arrays2 {
        @SafeVarargs
        static <T> List<T> of(T... items) {
            return java.util.Arrays.asList(items);
        }
    }
}
