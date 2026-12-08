package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** P3 response (contract PlantationLogDto). */
public class PlantationLogDto {

    public static class SpeciesRef {
        private long id;
        private String commonName;

        public long getId() { return id; }
        public String getCommonName() { return commonName; }
    }

    private long id;
    private SpeciesRef species;
    private int treeCount;
    private String locationName;
    @Nullable private Double latitude;
    @Nullable private Double longitude;
    private String plantedOn;
    @Nullable private String notes;
    private String createdAt;

    public long getId() { return id; }
    public SpeciesRef getSpecies() { return species; }
    public int getTreeCount() { return treeCount; }
    public String getLocationName() { return locationName; }
    @Nullable public Double getLatitude() { return latitude; }
    @Nullable public Double getLongitude() { return longitude; }
    public String getPlantedOn() { return plantedOn; }
    @Nullable public String getNotes() { return notes; }
    public String getCreatedAt() { return createdAt; }
}
