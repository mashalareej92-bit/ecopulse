package com.ecopulse.rainwater;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/**
 * R1 request body; rules from docs/api-contract.md section 4.
 * roofType is a String checked by @Pattern (not the enum) so a wrong value is reported as a
 * fieldErrors entry named "roofType" instead of an unreadable-body error.
 */
public record RainwaterRequest(

        @NotNull(message = "is required")
        @DecimalMin(value = "1", message = "must be between 1 and 5000")
        @DecimalMax(value = "5000", message = "must be between 1 and 5000")
        BigDecimal roofAreaM2,

        @NotNull(message = "is required")
        @Pattern(regexp = "CONCRETE|METAL|TILE|OTHER", message = "must be one of CONCRETE, METAL, TILE, OTHER")
        String roofType,

        @NotNull(message = "is required")
        @DecimalMin(value = "-90", message = "must be between -90 and 90")
        @DecimalMax(value = "90", message = "must be between -90 and 90")
        BigDecimal latitude,

        @NotNull(message = "is required")
        @DecimalMin(value = "-180", message = "must be between -180 and 180")
        @DecimalMax(value = "180", message = "must be between -180 and 180")
        BigDecimal longitude,

        @Min(value = 1, message = "must be between 1 and 16")
        @Max(value = 16, message = "must be between 1 and 16")
        Integer forecastDays,

        @DecimalMin(value = "0", message = "must be between 0 and 1000")
        @DecimalMax(value = "1000", message = "must be between 0 and 1000")
        BigDecimal manualRainfallMm) {

    public static final int DEFAULT_FORECAST_DAYS = 7;

    public int forecastDaysOrDefault() {
        return (forecastDays == null) ? DEFAULT_FORECAST_DAYS : forecastDays;
    }
}
