package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** R1 response (docs/api-contract.md, Rainwater calculator). */
public class RainwaterResponse {

    /** Values of rainfallSource. */
    public static final String SOURCE_FORECAST = "FORECAST";
    public static final String SOURCE_CACHED = "CACHED";
    public static final String SOURCE_MANUAL = "MANUAL";

    private long id;
    private double rainfallMm;
    private List<DailyRainfallDto> dailyRainfall;
    private double runoffFactor;
    private double harvestedLitres;
    private int suggestedTankLitres;
    private String rainfallSource;
    /** ISO-8601 UTC; null for MANUAL. */
    @Nullable private String forecastFetchedAt;
    private String formula;
    // Household sizing: all null unless the request had householdSize.
    @Nullable private Integer demandLitresPerDay;
    @Nullable private Double daysCovered;
    @Nullable private Integer recommendedTankLitres;
    /** The calculated need before rounding up to a common tank size. */
    @Nullable private Double exactTankLitres;
    /** The assumption behind demandLitresPerDay (litres per person per day, non-drinking use). */
    @Nullable private Integer litresPerPersonPerDay;
    @Nullable private String sizingNote;

    public long getId() { return id; }
    public double getRainfallMm() { return rainfallMm; }

    /** Never null: empty for MANUAL. */
    @NonNull
    public List<DailyRainfallDto> getDailyRainfall() {
        return dailyRainfall == null ? Collections.emptyList() : dailyRainfall;
    }

    public double getRunoffFactor() { return runoffFactor; }
    public double getHarvestedLitres() { return harvestedLitres; }
    public int getSuggestedTankLitres() { return suggestedTankLitres; }
    public String getRainfallSource() { return rainfallSource; }
    @Nullable public String getForecastFetchedAt() { return forecastFetchedAt; }
    public String getFormula() { return formula; }

    /** True when the request had a household, so the sizing fields are there. */
    public boolean hasHouseholdSizing() {
        return recommendedTankLitres != null && daysCovered != null && exactTankLitres != null;
    }

    @Nullable public Integer getDemandLitresPerDay() { return demandLitresPerDay; }
    @Nullable public Double getDaysCovered() { return daysCovered; }
    @Nullable public Integer getRecommendedTankLitres() { return recommendedTankLitres; }
    @Nullable public Double getExactTankLitres() { return exactTankLitres; }
    @Nullable public Integer getLitresPerPersonPerDay() { return litresPerPersonPerDay; }
    @Nullable public String getSizingNote() { return sizingNote; }
}
