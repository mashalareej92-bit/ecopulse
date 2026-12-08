package com.ecopulse.air;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Locale;

/** The ecopulse.air.* settings (application.yml). */
@Component("airSettings")
public class AirSettings {

    /** Open-Meteo's air data changes hourly, so the live source is never polled more often than this. */
    static final Duration MIN_LIVE_INTERVAL = Duration.ofMinutes(30);
    /** The simulator's rhythm, shared with the water simulator. */
    static final Duration SIMULATED_INTERVAL = Duration.ofMinutes(2);

    private final boolean live;
    private final Duration pollInterval;
    private final String baseUrl;

    public AirSettings(@Value("${ecopulse.air.source:live}") String source,
                       @Value("${ecopulse.air.poll-interval:30m}") Duration pollInterval,
                       @Value("${ecopulse.air.base-url:https://air-quality-api.open-meteo.com}") String baseUrl) {
        String choice = source.trim().toLowerCase(Locale.ROOT);
        if (!choice.equals("live") && !choice.equals("simulated")) {
            throw new IllegalStateException("ecopulse.air.source must be 'live' or 'simulated', was '" + source + "'");
        }
        this.live = choice.equals("live");
        if (live && pollInterval.compareTo(MIN_LIVE_INTERVAL) < 0) {
            LoggerFactory.getLogger(AirSettings.class).warn(
                    "ecopulse.air.poll-interval {} is too short; using {}", pollInterval, MIN_LIVE_INTERVAL);
            pollInterval = MIN_LIVE_INTERVAL;
        }
        this.pollInterval = pollInterval;
        this.baseUrl = baseUrl;
    }

    public boolean isLive() { return live; }
    public String getBaseUrl() { return baseUrl; }

    /** How often AirIngestJob runs: the poll interval when live, otherwise every 2 minutes. */
    public long getIntervalMillis() {
        return (live ? pollInterval : SIMULATED_INTERVAL).toMillis();
    }
}
