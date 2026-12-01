package com.ecopulse.user;

import com.ecopulse.station.StationDto;

import java.math.BigDecimal;
import java.time.Instant;

public record UserDto(
        Long id,
        String displayName,
        StationDto homeStation,
        BigDecimal pm25Threshold,
        BigDecimal pm10Threshold,
        boolean waterAlertsEnabled,
        Instant createdAt) {

    public static UserDto from(User u) {
        StationDto station = (u.getHomeStation() == null) ? null : StationDto.from(u.getHomeStation());
        return new UserDto(
                u.getId(), u.getDisplayName(), station,
                u.getPm25Threshold(), u.getPm10Threshold(),
                u.isWaterAlertsEnabled(), u.getCreatedAt());
    }
}