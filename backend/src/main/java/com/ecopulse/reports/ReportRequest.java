package com.ecopulse.reports;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * The JSON "data" part of M1; rules from docs/api-contract.md section 4.
 * category is a String checked by @Pattern (not the enum) so a wrong value is reported as a
 * fieldErrors entry named "category" instead of an unreadable-body error.
 */
public record ReportRequest(

        @NotNull(message = "is required")
        @Pattern(regexp = "SMOKE|WASTE_BURNING|GARBAGE_DUMPING|WATER_POLLUTION|INDUSTRIAL|OTHER",
                message = "must be one of SMOKE, WASTE_BURNING, GARBAGE_DUMPING, WATER_POLLUTION, INDUSTRIAL, OTHER")
        String category,

        @NotBlank(message = "is required")
        @Size(min = 10, max = 1000, message = "must be between 10 and 1000 characters")
        String description,

        @NotNull(message = "is required")
        @DecimalMin(value = "-90", message = "must be between -90 and 90")
        @DecimalMax(value = "90", message = "must be between -90 and 90")
        BigDecimal latitude,

        @NotNull(message = "is required")
        @DecimalMin(value = "-180", message = "must be between -180 and 180")
        @DecimalMax(value = "180", message = "must be between -180 and 180")
        BigDecimal longitude) {
}
