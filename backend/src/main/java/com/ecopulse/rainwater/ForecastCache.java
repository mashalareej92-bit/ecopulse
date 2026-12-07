package com.ecopulse.rainwater;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory forecast cache in front of WeatherClient, keyed by latitude/longitude rounded to
 * 2 decimals (about 1 km) plus the number of days. Entries are fresh for 30 minutes, but are kept
 * after that so an old forecast can still be served when Open-Meteo is down.
 */
@Component
public class ForecastCache {

    static final Duration TTL = Duration.ofMinutes(30);

    private static final Logger log = LoggerFactory.getLogger(ForecastCache.class);

    private final WeatherClient client;
    private final Clock clock;
    private final Map<Key, Entry> entries = new ConcurrentHashMap<>();

    @Autowired
    public ForecastCache(WeatherClient client) {
        this(client, Clock.systemUTC());
    }

    // Tests pass their own clock to move time past the TTL.
    ForecastCache(WeatherClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    /** The forecast for this place, with the source the R1 response reports. */
    public Lookup get(double lat, double lon, int days) {
        Key key = Key.of(lat, lon, days);
        Instant now = clock.instant();
        Entry cached = entries.get(key);

        if (cached != null && now.isBefore(cached.fetchedAt().plus(TTL))) {
            return new Lookup(cached.days(), RainfallSource.CACHED, cached.fetchedAt());
        }

        try {
            List<DailyRainfall> fetched = client.fetchDailyRainfall(lat, lon, days).days();
            Entry fresh = new Entry(List.copyOf(fetched), now);
            entries.put(key, fresh);
            return new Lookup(fresh.days(), RainfallSource.FORECAST, fresh.fetchedAt());
        } catch (RuntimeException ex) {
            if (cached != null) {
                log.warn("Weather fetch failed for {}; serving forecast from {} ({})", key, cached.fetchedAt(), ex.toString());
                return new Lookup(cached.days(), RainfallSource.CACHED, cached.fetchedAt());
            }
            log.warn("Weather fetch failed for {} and nothing is cached ({})", key, ex.toString());
            throw new WeatherUnavailableException(ex);
        }
    }

    // Tests share one Spring context, so they empty the cache between cases.
    void clear() {
        entries.clear();
    }

    /** Result of a lookup. forecastFetchedAt is when Open-Meteo produced these numbers (UTC). */
    public record Lookup(List<DailyRainfall> dailyRainfall, RainfallSource source, Instant forecastFetchedAt) {
    }

    private record Entry(List<DailyRainfall> days, Instant fetchedAt) {
    }

    // Coordinates stored as hundredths of a degree, so 33.6844 and 33.6812 share an entry.
    private record Key(long lat100, long lon100, int days) {
        static Key of(double lat, double lon, int days) {
            return new Key(Math.round(lat * 100), Math.round(lon * 100), days);
        }
    }
}
