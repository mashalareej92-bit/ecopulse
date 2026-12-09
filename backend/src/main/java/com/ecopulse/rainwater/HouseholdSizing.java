package com.ecopulse.rainwater;

import java.math.BigDecimal;

/** The household part of a tank recommendation (see RainwaterCalculator.sizeForHousehold). */
public record HouseholdSizing(
        int litresPerPersonPerDay,
        int demandLitresPerDay,
        BigDecimal daysCovered,
        BigDecimal exactTankLitres,
        int recommendedTankLitres,
        boolean capApplied,
        String note) {
}
