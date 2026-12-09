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
        String formula,
        // Household sizing: all null unless the request had householdSize. Not stored; worked out per request.
        Integer demandLitresPerDay,
        BigDecimal daysCovered,
        Integer recommendedTankLitres,
        BigDecimal exactTankLitres,
        Integer litresPerPersonPerDay,
        String sizingNote) {

    public static final String FORMULA = "Harvested water (L) = Rainfall (mm) x Roof area (m2) x Runoff factor";

    public static RainwaterResponse from(RainwaterCalculation c, List<DailyRainfall> dailyRainfall,
                                         Instant forecastFetchedAt) {
        return from(c, dailyRainfall, forecastFetchedAt, null);
    }

    /** @param sizing the household recommendation, or null when the request had no household */
    public static RainwaterResponse from(RainwaterCalculation c, List<DailyRainfall> dailyRainfall,
                                         Instant forecastFetchedAt, HouseholdSizing sizing) {
        return new RainwaterResponse(c.getId(), c.getRainfallMm(), dailyRainfall, c.getRunoffFactor(),
                c.getHarvestedLitres(), c.getSuggestedTankLitres(), c.getRainfallSource(),
                forecastFetchedAt, FORMULA,
                sizing == null ? null : sizing.demandLitresPerDay(),
                sizing == null ? null : sizing.daysCovered(),
                sizing == null ? null : sizing.recommendedTankLitres(),
                sizing == null ? null : sizing.exactTankLitres(),
                sizing == null ? null : sizing.litresPerPersonPerDay(),
                sizing == null ? null : sizing.note());
    }
}
