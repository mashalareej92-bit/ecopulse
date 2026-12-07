package com.ecopulse.rainwater;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ForecastCacheTest {

    private static final double LAT = 33.6844;
    private static final double LON = 73.0479;
    private static final Instant T0 = Instant.parse("2026-12-07T09:00:00Z");

    private final List<DailyRainfall> days = List.of(
            new DailyRainfall(LocalDate.of(2026, 12, 7), new BigDecimal("4.2")));

    private WeatherClient client;
    private MutableClock clock;
    private ForecastCache cache;

    @BeforeEach
    void setUp() {
        client = mock(WeatherClient.class);
        clock = new MutableClock(T0);
        cache = new ForecastCache(client, clock);
    }

    @Test
    void miss_callsClient_returnsForecast() {
        when(client.fetchDailyRainfall(LAT, LON, 7)).thenReturn(new ForecastResult(days));

        ForecastCache.Lookup result = cache.get(LAT, LON, 7);

        assertEquals(RainfallSource.FORECAST, result.source());
        assertEquals(days, result.dailyRainfall());
        assertEquals(T0, result.forecastFetchedAt());
    }

    @Test
    void freshHit_returnsCached_withoutCallingClientAgain() {
        when(client.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt())).thenReturn(new ForecastResult(days));
        cache.get(LAT, LON, 7);
        clock.advance(Duration.ofMinutes(29));

        // 33.6812 rounds to the same 2-decimal key as 33.6844.
        ForecastCache.Lookup result = cache.get(33.6812, 73.0461, 7);

        assertEquals(RainfallSource.CACHED, result.source());
        assertEquals(days, result.dailyRainfall());
        assertEquals(T0, result.forecastFetchedAt());
        verify(client, times(1)).fetchDailyRainfall(anyDouble(), anyDouble(), anyInt());
    }

    @Test
    void differentDays_isADifferentEntry() {
        when(client.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt())).thenReturn(new ForecastResult(days));
        cache.get(LAT, LON, 7);

        assertEquals(RainfallSource.FORECAST, cache.get(LAT, LON, 3).source());
    }

    @Test
    void expiredEntry_isRefetched() {
        when(client.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt())).thenReturn(new ForecastResult(days));
        cache.get(LAT, LON, 7);
        clock.advance(Duration.ofMinutes(30));

        ForecastCache.Lookup result = cache.get(LAT, LON, 7);

        assertEquals(RainfallSource.FORECAST, result.source());
        assertEquals(T0.plus(Duration.ofMinutes(30)), result.forecastFetchedAt());
    }

    @Test
    void clientFails_withStaleEntry_returnsCachedOldForecast() {
        when(client.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt()))
                .thenReturn(new ForecastResult(days))
                .thenThrow(new RuntimeException("timeout"));
        cache.get(LAT, LON, 7);
        clock.advance(Duration.ofHours(5));

        ForecastCache.Lookup result = cache.get(LAT, LON, 7);

        assertEquals(RainfallSource.CACHED, result.source());
        assertEquals(days, result.dailyRainfall());
        assertEquals(T0, result.forecastFetchedAt());
    }

    @Test
    void clientFails_withEmptyCache_throwsWeatherUnavailable() {
        when(client.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt()))
                .thenThrow(new RuntimeException("no network"));

        assertThrows(WeatherUnavailableException.class, () -> cache.get(LAT, LON, 7));
    }

    /** A clock the test moves forward by hand. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) { this.now = start; }

        void advance(Duration d) { now = now.plus(d); }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
