package com.ecopulse.plantation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Response of P3 (docs/api-contract.md, PlantationLogDto). */
public record PlantationLogDto(
        Long id,
        SpeciesRef species,
        int treeCount,
        String locationName,
        BigDecimal latitude,
        BigDecimal longitude,
        LocalDate plantedOn,
        String notes,
        Instant createdAt) {

    public record SpeciesRef(Long id, String commonName) {
    }

    public static PlantationLogDto from(PlantationLog log) {
        return new PlantationLogDto(log.getId(),
                new SpeciesRef(log.getSpecies().getId(), log.getSpecies().getCommonName()),
                log.getTreeCount(), log.getLocationName(), log.getLatitude(), log.getLongitude(),
                log.getPlantedOn(), log.getNotes(), log.getCreatedAt());
    }
}
