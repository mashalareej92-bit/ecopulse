package com.ecopulse.air;

import com.ecopulse.station.StationDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Response of Q1 and each item of Q2 (docs/api-contract.md, Air quality). */
public record AirReadingDto(
        Long id,
        StationDto station,
        BigDecimal pm25,
        BigDecimal pm10,
        AirQualityCategory category,
        List<String> healthAdvice,
        String source,
        Instant recordedAt) {

    public static AirReadingDto from(AirReading r) {
        return new AirReadingDto(
                r.getId(), StationDto.from(r.getStation()),
                r.getPm25(), r.getPm10(), r.getCategory(),
                HealthAdvice.forCategory(r.getCategory()),
                r.getSource(), r.getRecordedAt());
    }
}
