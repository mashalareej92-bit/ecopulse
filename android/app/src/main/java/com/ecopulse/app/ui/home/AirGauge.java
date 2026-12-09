package com.ecopulse.app.ui.home;

import androidx.annotation.Nullable;

import com.ecopulse.app.ui.air.AirCategoryStyle;

/**
 * Where a PM2.5 reading sits on the Home gauge: six equal segments, one per category (best to worst), and the
 * marker inside the segment of the reading's own category. The category can come from PM10, so a PM2.5 value
 * outside its band is held at the nearest edge of the segment. Bands: docs/thresholds.md section 1.
 * Plain Java, unit tested.
 */
public final class AirGauge {

    /** Lower edge of each category's PM2.5 band, CATEGORIES order. */
    private static final double[] LOWER = {0.0, 9.1, 35.5, 55.5, 125.5, 225.5};
    /** Upper edge; the last one is only a drawing limit, Hazardous has no upper bound. */
    private static final double[] UPPER = {9.0, 35.4, 55.4, 125.4, 225.4, 325.0};

    private AirGauge() { }

    public static int segments() {
        return AirCategoryStyle.CATEGORIES.size();
    }

    /**
     * Marker position from 0 (left edge) to 1 (right edge), or NaN when the category or the value is unusable
     * (no marker is drawn then).
     */
    public static float fraction(double pm25, @Nullable String category) {
        int index = AirCategoryStyle.index(category);
        if (index < 0 || Double.isNaN(pm25) || Double.isInfinite(pm25)) return Float.NaN;
        double low = LOWER[index];
        double high = UPPER[index];
        double within = (Math.max(low, Math.min(high, pm25)) - low) / (high - low);
        return (float) ((index + within) / segments());
    }
}
