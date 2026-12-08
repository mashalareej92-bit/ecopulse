package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** Q1 response and each item of Q2 (docs/api-contract.md, Air quality). */
public class AirReadingDto {

    private long id;
    @Nullable private StationDto station;
    private double pm25;
    private double pm10;
    /** GOOD, MODERATE, UNHEALTHY_SENSITIVE, UNHEALTHY, VERY_UNHEALTHY or HAZARDOUS. */
    private String category;
    @Nullable private List<String> healthAdvice;
    /** Always "SIMULATED" in v1. */
    private String source;
    /** ISO-8601 UTC. Convert to PKT for display. */
    private String recordedAt;

    public long getId() { return id; }
    @Nullable public StationDto getStation() { return station; }
    public double getPm25() { return pm25; }
    public double getPm10() { return pm10; }
    public String getCategory() { return category; }
    @NonNull public List<String> getHealthAdvice() {
        return healthAdvice == null ? Collections.emptyList() : healthAdvice;
    }
    public String getSource() { return source; }
    public String getRecordedAt() { return recordedAt; }
}
