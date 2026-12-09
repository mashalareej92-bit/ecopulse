package com.ecopulse.plantation;

/** Why a species got its verdict (P2 {@code species[].fitReasons}); the app turns each code into a plain sentence. */
public enum FitReason {
    /** It is the planting season. */
    SEASON_NOW,
    /** It is not the planting season yet. */
    PLAN_AHEAD,
    /** The home station's air is polluted and the species copes well with that. */
    TOLERATES_POLLUTION,
    /** The home station's air is polluted and the species copes badly with that. */
    SENSITIVE_TO_POLLUTION,
    /** The soil the user chose suits the species. */
    SUITS_SOIL,
    /** The soil the user chose does not suit the species. */
    POOR_SOIL_MATCH,
    /** A dry week is forecast and the species needs a lot of water. */
    NEEDS_WATER_DRY_WEEK,
    /** A dry week is forecast and the species needs little water. */
    DROUGHT_HARDY,
    /** Rain is forecast and the species uses water. */
    RAIN_EXPECTED
}
