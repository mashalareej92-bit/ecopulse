package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** P2 response. */
public class RecommendationsDto {

    private String region;
    /** SPRING or MONSOON. */
    private String season;
    private boolean isPlantingSeasonNow;
    /** Ends with the "general guidance only" disclaimer; always shown. */
    private String advice;
    @Nullable private List<SpeciesDto> species;
    /** Null without a home station or when the weather is unavailable. */
    @Nullable private RainOutlookDto rainOutlook;
    /** The overall answer for the area; null from an older server. */
    @Nullable private FeasibilityDto feasibility;

    public String getRegion() { return region; }
    public String getSeason() { return season; }
    public boolean isPlantingSeasonNow() { return isPlantingSeasonNow; }
    public String getAdvice() { return advice; }
    @NonNull public List<SpeciesDto> getSpecies() { return species == null ? Collections.emptyList() : species; }
    @Nullable public RainOutlookDto getRainOutlook() { return rainOutlook; }
    @Nullable public FeasibilityDto getFeasibility() { return feasibility; }
}
