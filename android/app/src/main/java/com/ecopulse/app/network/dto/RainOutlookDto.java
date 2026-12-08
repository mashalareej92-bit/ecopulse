package com.ecopulse.app.network.dto;

import androidx.annotation.Nullable;

/** P2's optional rainOutlook: forecast rain at the home station over the next 7 days. */
public class RainOutlookDto {

    /** WET, MODERATE or DRY. */
    @Nullable private String level;
    private double totalRainMm7d;

    @Nullable public String getLevel() { return level; }
    public double getTotalRainMm7d() { return totalRainMm7d; }
}
