package com.ecopulse.app.network.dto;

/**
 * The JSON "data" part of M1 POST /reports. Sent as its own multipart part with
 * Content-Type application/json (the backend answers 415 UNSUPPORTED_MEDIA_TYPE otherwise).
 */
public class CreateReportRequest {

    private final String category;
    private final String description;
    private final double latitude;
    private final double longitude;

    public CreateReportRequest(String category, String description, double latitude, double longitude) {
        this.category = category;
        this.description = description;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
}
