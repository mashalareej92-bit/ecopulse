package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** Contract section 2, UserDto (the device profile). Returned by U1 and U2. */
public class UserDto {

    private long id;
    /** Null until the user sets it. */
    @Nullable private String displayName;
    /** Null until the user picks a home station. */
    @Nullable private StationDto homeStation;
    private double pm25Threshold;
    private double pm10Threshold;
    private boolean waterAlertsEnabled;
    /** ISO-8601 UTC, e.g. "2026-11-28T10:00:00Z". Kept as a string; convert to PKT for display. */
    private String createdAt;

    public long getId() { return id; }
    @Nullable public String getDisplayName() { return displayName; }
    @Nullable public StationDto getHomeStation() { return homeStation; }
    public double getPm25Threshold() { return pm25Threshold; }
    public double getPm10Threshold() { return pm10Threshold; }
    public boolean isWaterAlertsEnabled() { return waterAlertsEnabled; }
    public String getCreatedAt() { return createdAt; }
}
