package com.ecopulse.rainwater;

import java.math.BigDecimal;

/**
 * Roof material and its runoff factor (the share of rain that reaches the tank).
 * These are our assumed typical coefficients for a simple estimate, not measured values.
 */
public enum RoofType {
    CONCRETE("0.85"),
    METAL("0.95"),
    TILE("0.80"),
    OTHER("0.70");

    private final BigDecimal runoffFactor;

    RoofType(String runoffFactor) {
        this.runoffFactor = new BigDecimal(runoffFactor);
    }

    public BigDecimal runoffFactor() {
        return runoffFactor;
    }
}
