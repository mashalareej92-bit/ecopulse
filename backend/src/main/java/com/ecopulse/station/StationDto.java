package com.ecopulse.station;

import java.math.BigDecimal;

public record StationDto(
        Long id,
        String name,
        String city,
        String region,
        BigDecimal latitude,
        BigDecimal longitude) {

    public static StationDto from(Station s) {
        return new StationDto(
                s.getId(), s.getName(), s.getCity(),
                s.getRegion(), s.getLatitude(), s.getLongitude());
    }
}