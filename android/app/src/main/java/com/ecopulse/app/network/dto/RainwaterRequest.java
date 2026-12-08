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

    public RainwaterRequest(double roofAreaM2, String roofType, double latitude, double longitude,
                            @Nullable Integer forecastDays, @Nullable Double manualRainfallMm) {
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
}
