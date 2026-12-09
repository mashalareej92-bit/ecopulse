package com.ecopulse.plantation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Response of P2. rainOutlook is null without a home station or when the weather is unavailable. */
public record RecommendationsDto(
        Region region,
        Season season,
        @JsonProperty("isPlantingSeasonNow") boolean isPlantingSeasonNow,
        String advice,
        List<SpeciesDto> species,
        RainOutlook rainOutlook) {

    /** The same recommendations with this rain outlook (may be null). */
    public RecommendationsDto withRainOutlook(RainOutlook outlook) {
        return new RecommendationsDto(region, season, isPlantingSeasonNow, advice, species, outlook);
    }
}
