package com.ecopulse.rainwater;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** R1 response, field for field as in docs/api-contract.md (Rainwater calculator). */
public record RainwaterResponse(
        Long id,
        BigDecimal rainfallMm,
        List<DailyRainfall> dailyRainfall,
        BigDecimal runoffFactor,
        BigDecimal harvestedLitres,
        int suggestedTankLitres,
        RainfallSource rainfallSource,
        Instant forecastFetchedAt,
        String formula) {

    public static final String FORMULA = "Harvested water (L) = Rainfall (mm) x Roof area (m2) x Runoff factor";

    public static RainwaterResponse from(RainwaterCalculation c, List<DailyRainfall> dailyRainfall,
                                         Instant forecastFetchedAt) {
        return new RainwaterResponse(c.getId(), c.getRainfallMm(), dailyRainfall, c.getRunoffFactor(),
                c.getHarvestedLitres(), c.getSuggestedTankLitres(), c.getRainfallSource(),
                forecastFetchedAt, FORMULA);
    }
}
