package com.ecopulse.plantation;

import java.util.List;

/** One entry of P2's {@code species}. */
public record SpeciesDto(
        Long id,
        String commonName,
        String urduName,
        String scientificName,
        String description,
        WaterNeed waterNeed,
        // Area-aware fit (P2): how well it fits now, why, and where to plant it. Indicative guidance only.
        FitVerdict fit,
        List<FitReason> fitReasons,
        List<PlantingContext> plantingContext) {

    public static SpeciesDto from(Species s, FitScorer.Result fit) {
        return new SpeciesDto(s.getId(), s.getCommonName(), s.getUrduName(), s.getScientificName(),
                s.getDescription(), s.getWaterNeed(), fit.verdict(), fit.reasons(),
                s.getPlantingContext().stream().sorted().toList());
    }
}
