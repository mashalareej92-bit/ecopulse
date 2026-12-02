package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/**
 * Body of U2 PUT /users/me/settings. PUT replaces the whole settings block, so every field is sent.
 * homeStationId is REQUIRED (contract U2 + backend @NotNull); displayName is the only optional field.
 */
public class UpdateSettingsRequest {

    @Nullable private final String displayName;
    private final long homeStationId;
    private final double pm25Threshold;
    private final double pm10Threshold;
    private final boolean waterAlertsEnabled;

    public UpdateSettingsRequest(@Nullable String displayName, long homeStationId,
                                 double pm25Threshold, double pm10Threshold,
                                 boolean waterAlertsEnabled) {
        this.displayName = displayName;
        this.homeStationId = homeStationId;
        this.pm25Threshold = pm25Threshold;
        this.pm10Threshold = pm10Threshold;
        this.waterAlertsEnabled = waterAlertsEnabled;
    }

    @Nullable public String getDisplayName() { return displayName; }
    public long getHomeStationId() { return homeStationId; }
    public double getPm25Threshold() { return pm25Threshold; }
    public double getPm10Threshold() { return pm10Threshold; }
    public boolean isWaterAlertsEnabled() { return waterAlertsEnabled; }
}
