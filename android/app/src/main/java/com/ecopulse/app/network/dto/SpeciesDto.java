package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** One entry of P2's species list. */
public class SpeciesDto {

    private long id;
    private String commonName;
    @Nullable private String urduName;
    private String scientificName;
    private String description;
    /** LOW, MEDIUM or HIGH. */
    private String waterNeed;
    /** GOOD_FIT, POSSIBLE or NOT_RECOMMENDED_NOW; null from an older server. Indicative guidance only. */
    @Nullable private String fit;
    /** One to three reason codes (FitText turns them into sentences). */
    @Nullable private List<String> fitReasons;
    /** Where it suits being planted: ROADSIDE, HOME_GARDEN, PARK, WATERSIDE. */
    @Nullable private List<String> plantingContext;

    public long getId() { return id; }
    public String getCommonName() { return commonName; }
    @Nullable public String getUrduName() { return urduName; }
    public String getScientificName() { return scientificName; }
    public String getDescription() { return description; }
    public String getWaterNeed() { return waterNeed; }
    @Nullable public String getFit() { return fit; }
    @NonNull public List<String> getFitReasons() { return fitReasons == null ? Collections.emptyList() : fitReasons; }
    @NonNull public List<String> getPlantingContext() {
        return plantingContext == null ? Collections.emptyList() : plantingContext;
    }
}
