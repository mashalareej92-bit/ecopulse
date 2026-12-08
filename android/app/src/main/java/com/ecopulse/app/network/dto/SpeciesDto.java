package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** One entry of P2's species list. */
public class SpeciesDto {

    private long id;
    private String commonName;
    @Nullable private String urduName;
    private String scientificName;
    private String description;
    /** LOW, MEDIUM or HIGH. */
    private String waterNeed;

    public long getId() { return id; }
    public String getCommonName() { return commonName; }
    @Nullable public String getUrduName() { return urduName; }
    public String getScientificName() { return scientificName; }
    public String getDescription() { return description; }
    public String getWaterNeed() { return waterNeed; }
}
