package com.ecopulse.user;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateSettingsRequest(

        @Size(min = 2, max = 60, message = "must be between 2 and 60 characters")
        String displayName,

        @NotNull(message = "is required")
        Long homeStationId,

        @NotNull(message = "is required")
        @DecimalMin(value = "1", message = "must be between 1 and 999")
        @DecimalMax(value = "999", message = "must be between 1 and 999")
        @Digits(integer = 3, fraction = 1, message = "must have at most 1 decimal place")
        BigDecimal pm25Threshold,

        @NotNull(message = "is required")
        @DecimalMin(value = "1", message = "must be between 1 and 999")
        @DecimalMax(value = "999", message = "must be between 1 and 999")
        @Digits(integer = 3, fraction = 1, message = "must have at most 1 decimal place")
        BigDecimal pm10Threshold,

        @NotNull(message = "is required")
        Boolean waterAlertsEnabled) {
}