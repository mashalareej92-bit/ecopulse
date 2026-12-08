package com.ecopulse.air;

import com.ecopulse.alerts.Alert;
import com.ecopulse.alerts.AlertRepository;
import com.ecopulse.alerts.AlertService;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What the job stores and alerts on, against H2, with the Open-Meteo call mocked. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional // every test rolls back
class AirIngestJobTest {

    @Autowired private StationRepository stationRepository;
    @Autowired private AirReadingRepository readingRepository;
    @Autowired private AirQualityClassifier classifier;
    @Autowired private AlertService alertService;
    @Autowired private AlertRepository alertRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbc;

    private final OpenMeteoAirSource openMeteo = mock(OpenMeteoAirSource.class);
    private final Instant hour = Instant.now().truncatedTo(ChronoUnit.HOURS).minus(Duration.ofHours(3));
    private Station station;

    @BeforeEach
    void seed() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Job Station', 'Lahore', 'PUNJAB_PLAINS', 31.5204, 74.3587)");
        station = stationRepository.findById(
                jdbc.queryForObject("SELECT id FROM station WHERE name = 'Job Station'", Long.class)).orElseThrow();
        User user = new User("ffffffff-0000-4000-8000-000000000001");
        user.updateSettings(null, station, new BigDecimal("55.5"), new BigDecimal("255.0"), true);
        userRepository.save(user);
    }

    private AirIngestJob job(String mode) {
        AirSettings settings = new AirSettings(mode, Duration.ofMinutes(30), "http://unused.invalid");
        return new AirIngestJob(settings, openMeteo, new SimulatedAirSource(), stationRepository,
                readingRepository, classifier, alertService);
    }

    private void liveReturns(String pm25, Instant at) {
        when(openMeteo.fetch(any())).thenReturn(List.of(
                new AirSample(station, new BigDecimal(pm25), new BigDecimal("90.0"), at, "LIVE")));
    }

    private List<AirReading> readings() {
        return readingRepository.findAll().stream().sorted(Comparator.comparing(AirReading::getId)).toList();
    }

    @Test
    void liveSample_isClassifiedSavedAndAlerted_atTheObservationTime() {
        liveReturns("80.0", hour);

        job("live").poll();

        AirReading saved = readings().get(0);
        assertEquals("LIVE", saved.getSource());
        assertEquals(hour, saved.getRecordedAt());
        assertEquals(AirQualityCategory.UNHEALTHY, saved.getCategory());
        Alert alert = alertRepository.findAll().get(0);
        assertEquals(hour, alert.getCreatedAt());
        assertTrue(alert.getMessage().endsWith("Modelled value (CAMS via Open-Meteo)."), alert.getMessage());
    }

    @Test
    void theSameObservationAgain_isNotStoredTwice() {
        AirIngestJob job = job("live");
        liveReturns("80.0", hour);

        job.poll();
        job.poll();
        liveReturns("82.0", hour.plus(Duration.ofHours(1)));
        job.poll();

        assertEquals(2, readings().size());
        assertEquals(2, alertRepository.count(), "an hour apart, so outside the 30-minute de-duplication");
    }

    @Test
    void theSameObservation_isStillSkipped_afterASimulatedFallbackInBetween() {
        AirIngestJob job = job("live");
        liveReturns("10.0", hour);
        job.poll();
        when(openMeteo.fetch(any())).thenThrow(new IllegalStateException("down"));
        job.poll();
        org.mockito.Mockito.reset(openMeteo);
        liveReturns("10.0", hour);
        job.poll();

        assertEquals(List.of("LIVE", "SIMULATED"), readings().stream().map(AirReading::getSource).toList());
    }

    @Test
    void liveFails_aSimulatedReadingIsStored_andNothingIsThrown() {
        when(openMeteo.fetch(any())).thenThrow(new IllegalStateException("down"));

        job("live").poll();

        assertEquals(List.of("SIMULATED"), readings().stream().map(AirReading::getSource).toList());
    }

    @Test
    void liveStartup_fetchesOnce_withoutInventingHistory() {
        liveReturns("10.0", hour);

        job("live").onStartup();

        assertEquals(1, readings().size());
    }

    @Test
    void simulatedMode_neverCallsOpenMeteo_andBackfillsWithoutAlerts() {
        AirIngestJob job = job("simulated");

        job.onStartup();

        assertEquals(AirIngestJob.BACKFILL_HOURS, readings().size());
        assertEquals(0, alertRepository.count());
        job.poll();
        assertEquals(AirIngestJob.BACKFILL_HOURS + 1, readings().size());
        verify(openMeteo, never()).fetch(any());
    }
}
