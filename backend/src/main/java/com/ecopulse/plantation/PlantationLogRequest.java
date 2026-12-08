package com.ecopulse.plantation;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body of P3 (rules: docs/api-contract.md section 4). treeCount is a BigDecimal so that 2.5 is rejected
 * rather than silently cut to 2. The date range depends on today, so PlantationService checks it.
 */
public record PlantationLogRequest(

        @NotNull(message = "is required")
        Long speciesId,

        @NotNull(message = "is required")
        @DecimalMin(value = "1", message = "must be between 1 and 10000")
        @DecimalMax(value = "10000", message = "must be between 1 and 10000")
        @Digits(integer = 5, fraction = 0, message = "must be a whole number")
        BigDecimal treeCount,

        @NotBlank(message = "is required")
        @Size(min = 2, max = 120, message = "must be between 2 and 120 characters")
        String locationName,

        @DecimalMin(value = "-90", message = "must be between -90 and 90")
        @DecimalMax(value = "90", message = "must be between -90 and 90")
        BigDecimal latitude,

        @DecimalMin(value = "-180", message = "must be between -180 and 180")
        @DecimalMax(value = "180", message = "must be between -180 and 180")
        BigDecimal longitude,

        @NotNull(message = "is required")
        LocalDate plantedOn,

        @Size(max = 500, message = "must be at most 500 characters")
        String notes) {
}
