package com.ecopulse.air;

import com.ecopulse.station.Station;

import java.math.BigDecimal;
import java.time.Instant;

/** One station's PM2.5 and PM10 (µg/m³, 1 decimal) at a moment, and where they came from (LIVE or SIMULATED). */
public record AirSample(
        Station station,
        BigDecimal pm25,
        BigDecimal pm10,
        Instant observedAt,
        String source) {
}
