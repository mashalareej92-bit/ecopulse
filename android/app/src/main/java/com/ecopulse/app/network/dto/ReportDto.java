package com.ecopulse.app.network.dto;

/** Contract ReportDto: returned by M1, M2 (as a list) and M3. The photo itself comes from M4. */
public class ReportDto {

    private long id;
    /** SMOKE, WASTE_BURNING, GARBAGE_DUMPING, WATER_POLLUTION, INDUSTRIAL or OTHER. */
    private String category;
    private String description;
    private double latitude;
    private double longitude;
    private boolean hasPhoto;
    /** The reporter's display name, or "Anonymous" (decided by the backend). */
    private String reporterName;
    /** ISO-8601 UTC, e.g. "2026-12-08T08:32:48.634504Z". Convert to PKT for display. */
    private String createdAt;

    public long getId() { return id; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public boolean hasPhoto() { return hasPhoto; }
    public String getReporterName() { return reporterName; }
    public String getCreatedAt() { return createdAt; }
}
