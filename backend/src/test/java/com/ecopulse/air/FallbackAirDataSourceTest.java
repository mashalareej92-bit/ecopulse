package com.ecopulse.air;

import com.ecopulse.station.Station;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FallbackAirDataSourceTest {

    private final List<Station> stations = Stations.seeded().subList(0, 3);
    private final AirDataSource live = mock(AirDataSource.class);
    private final AirDataSource backup = mock(AirDataSource.class);
    private final FallbackAirDataSource source = new FallbackAirDataSource(live, backup);

    private static AirSample sample(Station station, String from) {
        return new AirSample(station, BigDecimal.ONE, BigDecimal.TEN, Instant.parse("2026-12-08T17:00:00Z"), from);
    }

    private void backupAnswersWhateverIsAsked() {
        when(backup.fetch(any())).thenAnswer(call -> call.<List<Station>>getArgument(0).stream()
                .map(s -> sample(s, "SIMULATED")).toList());
    }

    private List<String> sources() {
        return source.fetch(stations).stream().map(AirSample::source).toList();
    }

    @Test
    void liveWorks_backupIsNotUsed() {
        when(live.fetch(stations)).thenReturn(stations.stream().map(s -> sample(s, "LIVE")).toList());

        assertEquals(List.of("LIVE", "LIVE", "LIVE"), sources());
        verify(backup, never()).fetch(any());
    }

    @Test
    void liveThrows_everyStationIsSimulated() {
        when(live.fetch(stations)).thenThrow(new IllegalStateException("timed out"));
        backupAnswersWhateverIsAsked();

        assertEquals(List.of("SIMULATED", "SIMULATED", "SIMULATED"), sources());
        verify(backup).fetch(stations);
    }

    @Test
    void aStationLiveHasNothingFor_isTheOnlyOneSimulated_andOrderIsKept() {
        when(live.fetch(stations)).thenReturn(List.of(sample(stations.get(0), "LIVE"), sample(stations.get(2), "LIVE")));
        backupAnswersWhateverIsAsked();

        assertEquals(List.of("LIVE", "SIMULATED", "LIVE"), sources());
        verify(backup).fetch(List.of(stations.get(1)));
    }
}
