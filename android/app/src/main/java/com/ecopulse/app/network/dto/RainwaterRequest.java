package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/**
 * Body of R1 POST /rainwater/calculate. Gson leaves null fields out of the JSON, and the backend
 * reads a missing field as null: forecastDays is null in manual mode, manualRainfallMm in forecast mode.
 */
public class RainwaterRequest {

    private final double roofAreaM2;
    /** CONCRETE, METAL, TILE or OTHER. */
    private final String roofType;
    private final double latitude;
    private final double longitude;
    @Nullable private final Integer forecastDays;
    @Nullable private final Double manualRainfallMm;
    /** Optional: people in the household, 1 to 50. Sent only together with a tank recommendation request. */
    @Nullable private final Integer householdSize;
    /** Optional: days of household use the tank should cover, 1 to 60; the server's default is 14. */
    @Nullable private final Integer storageDays;

    public RainwaterRequest(double roofAreaM2, String roofType, double latitude, double longitude,
                            @Nullable Integer forecastDays, @Nullable Double manualRainfallMm) {
        this(roofAreaM2, roofType, latitude, longitude, forecastDays, manualRainfallMm, null, null);
    }

    public RainwaterRequest(double roofAreaM2, String roofType, double latitude, double longitude,
                            @Nullable Integer forecastDays, @Nullable Double manualRainfallMm,
                            @Nullable Integer householdSize, @Nullable Integer storageDays) {
        this.householdSize = householdSize;
        this.storageDays = storageDays;
        this.roofAreaM2 = roofAreaM2;
        this.roofType = roofType;
        this.latitude = latitude;
        this.longitude = longitude;
        this.forecastDays = forecastDays;
        this.manualRainfallMm = manualRainfallMm;
    }

    public double getRoofAreaM2() { return roofAreaM2; }
    public String getRoofType() { return roofType; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    @Nullable public Integer getForecastDays() { return forecastDays; }
    @Nullable public Double getManualRainfallMm() { return manualRainfallMm; }
    @Nullable public Integer getHouseholdSize() { return householdSize; }
    @Nullable public Integer getStorageDays() { return storageDays; }
}
