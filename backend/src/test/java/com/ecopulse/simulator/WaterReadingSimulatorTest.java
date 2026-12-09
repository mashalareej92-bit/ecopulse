package com.ecopulse.simulator;

import com.ecopulse.station.Station;
import com.ecopulse.water.WaterLevel;
import com.ecopulse.water.WaterQualityClassifier;
import com.ecopulse.water.WaterReading;
import com.ecopulse.water.WaterReadingRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The shape of the simulated water data: calm drift, rare smooth excursions, never outside the limits of
 * docs/thresholds.md section 3. Seeded, so every run is the same.
 */
class WaterReadingSimulatorTest {

    private static final Instant START = Instant.parse("2026-12-01T00:00:00Z");
    private static final Duration TICK = Duration.ofMinutes(2);
    private static final int DAYS = 60;
    private static final int STATIONS = 5;

    /** Every reading of every station for DAYS days at the live 2-minute rhythm, in time order per station. */
    private static List<List<WaterReading>> run(long seed, Duration step, int readings) {
        WaterReadingRepository repository = mock(WaterReadingRepository.class);
        List<WaterReading> saved = new ArrayList<>();
        when(repository.save(any())).thenAnswer(call -> {
            saved.add(call.getArgument(0));
            return call.getArgument(0);
        });
        WaterReadingSimulator simulator = new WaterReadingSimulator(repository, new WaterQualityClassifier(),
                new Random(seed));
        List<Station> stations = new ArrayList<>();
        for (long id = 1; id <= STATIONS; id++) {
            Station s = mock(Station.class);
            when(s.getId()).thenReturn(id);
            stations.add(s);
        }
        for (int i = 0; i < readings; i++) {
            Instant at = START.plus(step.multipliedBy(i));
            stations.forEach(s -> simulator.record(s, at));
        }
        List<List<WaterReading>> byStation = new ArrayList<>();
        for (int s = 0; s < STATIONS; s++) byStation.add(new ArrayList<>());
        for (int i = 0; i < saved.size(); i++) byStation.get(i % STATIONS).add(saved.get(i));
        return byStation;
    }

    private static List<List<WaterReading>> twoMinuteRun() {
        return run(2026, TICK, (int) (Duration.ofDays(DAYS).toMinutes() / TICK.toMinutes()));
    }

    private static List<WaterReading> all(List<List<WaterReading>> byStation) {
        return byStation.stream().flatMap(List::stream).toList();
    }

    private static double ph(WaterReading r) { return r.getPh().doubleValue(); }
    private static double tds(WaterReading r) { return r.getTdsMgL().doubleValue(); }
    private static double turbidity(WaterReading r) { return r.getTurbidityNtu().doubleValue(); }

    private static boolean typical(WaterReading r) {
        return ph(r) >= 6.8 && ph(r) <= 8.2 && tds(r) >= 150 && tds(r) <= 450
                && turbidity(r) >= 0.5 && turbidity(r) <= 4;
    }

    /** Runs of consecutive readings that are not NORMAL, per station. */
    private static List<WaterLevel> episodes(List<List<WaterReading>> byStation) {
        List<WaterLevel> worst = new ArrayList<>();
        for (List<WaterReading> readings : byStation) {
            WaterLevel current = null;
            for (WaterReading r : readings) {
                if (r.getStatus() != WaterLevel.NORMAL) {
                    current = current == null ? r.getStatus() : current.worse(r.getStatus());
                } else if (current != null) {
                    worst.add(current);
                    current = null;
                }
            }
            if (current != null) worst.add(current);
        }
        return worst;
    }

    @Test
    void everyReadingStaysInsideTheSpikeLimitsOfThresholds() {
        for (WaterReading r : all(twoMinuteRun())) {
            assertTrue(ph(r) >= 5.8 && ph(r) <= 9.2, "pH " + ph(r));
            assertTrue(tds(r) >= 150 && tds(r) <= 1200, "TDS " + tds(r));
            assertTrue(turbidity(r) >= 0.5 && turbidity(r) <= 12, "turbidity " + turbidity(r));
        }
    }

    @Test
    void mostReadingsAreNormalAndOnTheirTypicalDrift() {
        List<WaterReading> readings = all(twoMinuteRun());
        long notNormal = readings.stream().filter(r -> r.getStatus() != WaterLevel.NORMAL).count();
        long offTypical = readings.stream().filter(r -> !typical(r)).count();

        assertTrue(notNormal < 0.05 * readings.size(), "not NORMAL: " + notNormal + " of " + readings.size());
        assertTrue(offTypical < 0.08 * readings.size(), "off the typical range: " + offTypical);
        assertTrue(notNormal > 0, "alerts must still be possible");
    }

    @Test
    void eventsAreRare_aboutOneEveryTenHoursPerStation() {
        List<WaterLevel> episodes = episodes(twoMinuteRun());
        double perStationPerDay = episodes.size() / (double) (STATIONS * DAYS);

        // Mean 2.4 a day; the old simulator reached a non-NORMAL reading about every 40 minutes (36 a day).
        assertTrue(perStationPerDay > 1.2 && perStationPerDay < 4.0, "episodes per station per day: " + perStationPerDay);
    }

    @Test
    void mostEventsPeakAtCaution_andNeedsFurtherTestingIsRare() {
        List<WaterLevel> episodes = episodes(twoMinuteRun());
        long severe = episodes.stream().filter(l -> l == WaterLevel.NEEDS_FURTHER_TESTING).count();
        long caution = episodes.stream().filter(l -> l == WaterLevel.CAUTION).count();

        assertTrue(caution > 0 && severe > 0, "both states can occur: " + caution + " / " + severe);
        assertTrue(severe < 0.30 * episodes.size(), "severe share: " + severe + " of " + episodes.size());
    }

    @Test
    void readingsMoveSmoothly_noJumpsBetweenNeighbours() {
        double maxPh = 0, maxTds = 0, maxTurbidity = 0;
        for (List<WaterReading> readings : twoMinuteRun()) {
            for (int i = 1; i < readings.size(); i++) {
                maxPh = Math.max(maxPh, Math.abs(ph(readings.get(i)) - ph(readings.get(i - 1))));
                maxTds = Math.max(maxTds, Math.abs(tds(readings.get(i)) - tds(readings.get(i - 1))));
                maxTurbidity = Math.max(maxTurbidity,
                        Math.abs(turbidity(readings.get(i)) - turbidity(readings.get(i - 1))));
            }
        }
        // The old spikes jumped by 1.5 pH, 900 mg/L or 10 NTU between two neighbouring readings.
        assertTrue(maxPh <= 0.5, "largest pH step: " + maxPh);
        assertTrue(maxTds <= 250, "largest TDS step: " + maxTds);
        assertTrue(maxTurbidity <= 2.5, "largest turbidity step: " + maxTurbidity);
    }

    @Test
    void hourlyHistoryBackfill_isCalm() {
        // SensorSimulator backfills 24 hourly readings; no event may start between readings that far apart.
        List<WaterReading> readings = all(run(7, Duration.ofHours(1), 24 * 365));

        assertEquals(0, readings.stream().filter(r -> r.getStatus() != WaterLevel.NORMAL).count());
        assertTrue(readings.stream().allMatch(WaterReadingSimulatorTest::typical));
    }

    @Test
    void sameSeed_sameData() {
        assertEquals(ph(twoMinuteRun().get(0).get(5000)), ph(twoMinuteRun().get(0).get(5000)));
    }
}
