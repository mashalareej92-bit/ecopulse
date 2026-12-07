package com.ecopulse.water;

/**
 * Water levels (docs/thresholds.md section 2). EcoPulse's own simplification, not part of any standard.
 * Declared from best to worst: the classifier relies on this order to pick the worst parameter.
 * Used both for a reading's overall {@code status} and for each {@code flags[].level}.
 */
public enum WaterLevel {
    NORMAL,
    CAUTION,
    NEEDS_FURTHER_TESTING;

    public WaterLevel worse(WaterLevel other) {
        return (other.ordinal() > this.ordinal()) ? other : this;
    }
}
