package com.ecopulse.plantation;

/** One entry of P2's {@code species}. */
public record SpeciesDto(
        Long id,
        String commonName,
        String urduName,
        String scientificName,
        String description,
        WaterNeed waterNeed) {

    public static SpeciesDto from(Species s) {
        return new SpeciesDto(s.getId(), s.getCommonName(), s.getUrduName(), s.getScientificName(),
                s.getDescription(), s.getWaterNeed());
    }
}
