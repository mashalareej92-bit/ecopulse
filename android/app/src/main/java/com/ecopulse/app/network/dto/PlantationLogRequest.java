package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** Body of P3. Gson leaves null fields out; latitude and longitude are optional and the app does not send them. */
public class PlantationLogRequest {

    private final long speciesId;
    private final int treeCount;
    private final String locationName;
    @Nullable private final Double latitude;
    @Nullable private final Double longitude;
    /** Plain date, yyyy-MM-dd. */
    private final String plantedOn;
    @Nullable private final String notes;

    public PlantationLogRequest(long speciesId, int treeCount, String locationName, String plantedOn,
                                @Nullable String notes) {
        this.speciesId = speciesId;
        this.treeCount = treeCount;
        this.locationName = locationName;
        this.latitude = null;
        this.longitude = null;
        this.plantedOn = plantedOn;
        this.notes = notes;
    }

    public long getSpeciesId() { return speciesId; }
    public int getTreeCount() { return treeCount; }
    public String getLocationName() { return locationName; }
    public String getPlantedOn() { return plantedOn; }
    @Nullable public String getNotes() { return notes; }
}
