package com.ecopulse.plantation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response of P2. rainOutlook is null without a home station or when the weather is unavailable. feasibility is the
 * overall answer for the area; species are sorted by fit.
 */
public record RecommendationsDto(
        Region region,
        Season season,
        @JsonProperty("isPlantingSeasonNow") boolean isPlantingSeasonNow,
        String advice,
        List<SpeciesDto> species,
        RainOutlook rainOutlook,
        Feasibility feasibility) {
}
