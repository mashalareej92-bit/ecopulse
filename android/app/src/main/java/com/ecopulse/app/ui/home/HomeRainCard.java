package com.ecopulse.app.ui.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.RainOutlookDto;
import com.ecopulse.app.ui.plantation.RainTip;

/**
 * What the Rain card on Home shows. The only rain data the app can get without the backend changing is the
 * rain outlook that the plantation advice call (P2) returns for the home station; without it the card is an
 * action card that opens the Rainwater calculator. Plain Java, unit tested.
 */
public final class HomeRainCard {

    public enum Kind { OUTLOOK, ACTION }

    @NonNull public final Kind kind;
    /** Index into RainTip.LEVELS (WET, MODERATE, DRY) for OUTLOOK, otherwise -1. */
    public final int level;
    /** Rain expected over the next 7 days, in mm; only for OUTLOOK. */
    public final double mm;

    private HomeRainCard(@NonNull Kind kind, int level, double mm) {
        this.kind = kind;
        this.level = level;
        this.mm = mm;
    }

    @NonNull
    public static HomeRainCard of(@Nullable RainOutlookDto outlook) {
        int level = outlook == null || outlook.getLevel() == null ? -1 : RainTip.LEVELS.indexOf(outlook.getLevel());
        if (outlook == null || level < 0) return new HomeRainCard(Kind.ACTION, -1, 0);
        double mm = outlook.getTotalRainMm7d();
        return new HomeRainCard(Kind.OUTLOOK, level, Double.isNaN(mm) || mm < 0 ? 0 : mm);
    }
}
