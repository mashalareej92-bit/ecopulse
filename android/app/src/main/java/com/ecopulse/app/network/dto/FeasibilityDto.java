package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** P2 {@code feasibility}: the overall answer for the area, and which inputs it used. */
public class FeasibilityDto {

    /** GOOD_TIME, CAUTION or PLAN_AHEAD. */
    @Nullable private String level;
    /** One sentence, in English, from the server; ends by saying what was not considered, if anything. */
    @Nullable private String summary;
    private boolean homeStationUsed;
    private boolean airQualityUsed;
    private boolean rainOutlookUsed;
    private boolean soilUsed;

    @Nullable public String getLevel() { return level; }
    @Nullable public String getSummary() { return summary; }
    public boolean isHomeStationUsed() { return homeStationUsed; }
    public boolean isAirQualityUsed() { return airQualityUsed; }
    public boolean isRainOutlookUsed() { return rainOutlookUsed; }
    public boolean isSoilUsed() { return soilUsed; }
}
