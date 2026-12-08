package com.ecopulse.simulator;

import com.ecopulse.alerts.AlertService;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Where SensorSimulator hands the readings to AlertService. */
class SensorSimulatorTest {

    private final ReadingSimulator sensor = mock(ReadingSimulator.class);
    private final StationRepository stations = mock(StationRepository.class);
    private final AlertService alerts = mock(AlertService.class);
    private final SensorSimulator simulator = new SensorSimulator(List.of(sensor), stations, alerts);

    private static Station station(long id) {
        Station s = mock(Station.class);
        when(s.getId()).thenReturn(id);
        return s;
    }

    @Test
    void tick_evaluatesAfterSaving_withTheSameTimestamp() {
        Station station = station(1);
        when(stations.findAll()).thenReturn(List.of(station));

        simulator.tick();

        ArgumentCaptor<Instant> recorded = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> evaluated = ArgumentCaptor.forClass(Instant.class);
        InOrder order = inOrder(sensor, alerts);
        order.verify(sensor).record(eq(station), recorded.capture());
        order.verify(alerts).evaluateStation(eq(1L), evaluated.capture());
        assertEquals(recorded.getValue(), evaluated.getValue());
    }

    @Test
    void tick_aFailingAlertCheck_doesNotStopTheOtherStations() {
        List<Station> two = List.of(station(1), station(2));
        when(stations.findAll()).thenReturn(two);
        doThrow(new IllegalStateException("boom")).when(alerts).evaluateStation(eq(1L), any());

        simulator.tick();

        verify(sensor, times(2)).record(any(), any());
        verify(alerts).evaluateStation(eq(2L), any());
    }

    @Test
    void backfill_neverCreatesAlerts() {
        List<Station> one = List.of(station(1));
        when(stations.findAll()).thenReturn(one);

        simulator.backfillMissingHistory();

        verify(sensor, times(SensorSimulator.BACKFILL_HOURS)).record(any(), any());
        verify(alerts, never()).evaluateStation(any(), any());
    }
}
