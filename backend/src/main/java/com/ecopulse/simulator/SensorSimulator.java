package com.ecopulse.simulator;

import com.ecopulse.alerts.AlertService;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Drives every {@link ReadingSimulator} (today only WaterReadingSimulator; air readings are AirIngestJob's).
 * - On start: a station with no readings gets 24 hourly readings, so history charts have data at once.
 * - Every 2 minutes: one new reading per station per simulator, then AlertService checks those readings.
 *   Backfilled history is never alerted on.
 * Turned off with ecopulse.simulator.enabled=false (the test profile does this).
 */
@Component
@ConditionalOnProperty(prefix = "ecopulse.simulator", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SensorSimulator {

    private static final Logger log = LoggerFactory.getLogger(SensorSimulator.class);
    static final int BACKFILL_HOURS = 24;

    private final List<ReadingSimulator> simulators;
    private final StationRepository stationRepository;
    private final AlertService alertService;

    public SensorSimulator(List<ReadingSimulator> simulators, StationRepository stationRepository,
                           AlertService alertService) {
        this.simulators = simulators;
        this.stationRepository = stationRepository;
        this.alertService = alertService;
    }

    /** Readings at now-23h, now-22h ... now. Runs once the app is fully started. */
    @EventListener(ApplicationReadyEvent.class)
    public void backfillMissingHistory() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        for (Station station : stationRepository.findAll()) {
            for (ReadingSimulator simulator : simulators) {
                if (simulator.hasReadings(station)) {
                    continue;
                }
                for (int h = BACKFILL_HOURS - 1; h >= 0; h--) {
                    simulator.record(station, now.minus(Duration.ofHours(h)));
                }
                log.info("Backfilled {} hourly {} readings for {}", BACKFILL_HOURS, simulator.name(), station.getName());
            }
        }
    }

    // First run 2 minutes after start: the backfill above already wrote a reading for "now".
    @Scheduled(initialDelay = 2, fixedRate = 2, timeUnit = TimeUnit.MINUTES)
    public void tick() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        for (Station station : stationRepository.findAll()) {
            for (ReadingSimulator simulator : simulators) {
                try {
                    simulator.record(station, now);
                } catch (RuntimeException e) {
                    // One failing station must not stop the others.
                    log.error("Simulating {} for {} failed", simulator.name(), station.getName(), e);
                }
            }
            try {
                alertService.evaluateStation(station.getId(), now);
            } catch (RuntimeException e) {
                // Alerts must never stop the readings.
                log.error("Evaluating alerts for {} failed", station.getName(), e);
            }
        }
        log.debug("Simulated readings at {}", now);
    }
}
