package com.ecopulse.plantation;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Response of P2. */
public record RecommendationsDto(
        Region region,
        Season season,
        @JsonProperty("isPlantingSeasonNow") boolean isPlantingSeasonNow,
        String advice,
        List<SpeciesDto> species) {
}
