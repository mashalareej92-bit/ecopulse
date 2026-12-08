package com.ecopulse.air;

import com.ecopulse.alerts.AlertService;
import com.ecopulse.common.EnvironmentalReading;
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

/**
 * Stores air readings for every station and raises their alerts.
 * - Live (default): at start-up and then every ecopulse.air.poll-interval, one request for all stations,
 *   with simulated values as the fallback.
 * - Simulated: every 2 minutes, and on first start a station with no readings gets 24 hourly ones.
 * Turned off together with the water simulator by ecopulse.simulator.enabled=false (the test profile).
 */
@Component
@ConditionalOnProperty(prefix = "ecopulse.simulator", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AirIngestJob {

    private static final Logger log = LoggerFactory.getLogger(AirIngestJob.class);
    static final int BACKFILL_HOURS = 24;

    private final boolean live;
    private final AirDataSource source;
    private final SimulatedAirSource simulated;
    private final StationRepository stationRepository;
    private final AirReadingRepository readingRepository;
    private final AirQualityClassifier classifier;
    private final AlertService alertService;

    public AirIngestJob(AirSettings settings, OpenMeteoAirSource openMeteo, SimulatedAirSource simulated,
                        StationRepository stationRepository, AirReadingRepository readingRepository,
                        AirQualityClassifier classifier, AlertService alertService) {
        this.live = settings.isLive();
        this.source = live ? new FallbackAirDataSource(openMeteo, simulated) : simulated;
        this.simulated = simulated;
        this.stationRepository = stationRepository;
        this.readingRepository = readingRepository;
        this.classifier = classifier;
        this.alertService = alertService;
    }

    /**
     * Live: fetch at once, with no invented history. Simulated: backfill so the charts have data
     * (never alerted on).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (live) {
            poll();
            return;
        }
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        for (Station station : stationRepository.findAll()) {
            if (readingRepository.existsByStationId(station.getId())) {
                continue;
            }
            for (int h = BACKFILL_HOURS - 1; h >= 0; h--) {
                save(simulated.sample(station, now.minus(Duration.ofHours(h))));
            }
            log.info("Backfilled {} hourly air readings for {}", BACKFILL_HOURS, station.getName());
        }
    }

    /** One round. Nothing is ever thrown to the scheduler, and one station's failure does not stop the rest. */
    @Scheduled(initialDelayString = "#{@airSettings.intervalMillis}", fixedRateString = "#{@airSettings.intervalMillis}")
    public void poll() {
        try {
            List<Station> stations = stationRepository.findAll();
            if (stations.isEmpty()) {
                return;
            }
            source.fetch(stations).forEach(this::store);
        } catch (RuntimeException e) {
            log.error("Fetching air readings failed", e);
        }
    }

    private void store(AirSample sample) {
        try {
            // Open-Meteo repeats an observation until the next hour's is out.
            if (EnvironmentalReading.SOURCE_LIVE.equals(sample.source())
                    && readingRepository.existsByStationIdAndSourceAndRecordedAt(
                            sample.station().getId(), sample.source(), sample.observedAt())) {
                return;
            }
            alertService.evaluate(save(sample));
        } catch (RuntimeException e) {
            log.error("Storing the air reading for {} failed", sample.station().getName(), e);
        }
    }

    private AirReading save(AirSample s) {
        return readingRepository.save(new AirReading(s.station(), s.pm25(), s.pm10(),
                classifier.classify(s.pm25(), s.pm10()), s.source(), s.observedAt()));
    }
}
