package com.ecopulse.app.ui.common;

import java.util.Locale;

/**
 * The y axis of {@link LineChartView}: a range with a little room above and below the data, rounded out
 * to a "nice" step (1, 2 or 5 times a power of ten), so the gridline labels are round numbers.
 * Plain Java, so it is unit tested on the JVM.
 */
public final class ChartScale {

    /** Aim for about four gaps between gridlines. */
    private static final int TARGET_STEPS = 4;
    private static final float PADDING_SHARE = 0.1f;

    public final float min;
    public final float max;
    public final float step;

    private ChartScale(float min, float max, float step) {
        this.min = min;
        this.max = max;
        this.step = step;
    }

    /**
     * Scale for data between dataMin and dataMax (NaN/infinite: no data, gives 0 to 1).
     * Data that is never negative never gets a negative axis.
     */
    public static ChartScale of(float dataMin, float dataMax) {
        if (!isFinite(dataMin) || !isFinite(dataMax)) return new ChartScale(0f, 1f, 0.25f);
        if (dataMin > dataMax) {
            float t = dataMin;
            dataMin = dataMax;
            dataMax = t;
        }
        float span = dataMax - dataMin;
        // A flat line still gets some height: one unit (or 10% of the value) either side.
        float pad = span > 0f ? span * PADDING_SHARE : Math.max(1f, Math.abs(dataMax) * PADDING_SHARE);
        float lo = dataMin - pad;
        float hi = dataMax + pad;
        if (dataMin >= 0f && lo < 0f) lo = 0f;

        float step = niceStep((hi - lo) / TARGET_STEPS);
        lo = (float) (Math.floor(lo / step) * step);
        hi = (float) (Math.ceil(hi / step) * step);
        return new ChartScale(lo, hi, step);
    }

    /** 1, 2 or 5 times a power of ten, at least the rough step. */
    static float niceStep(float rough) {
        if (!(rough > 0f) || !isFinite(rough)) return 1f;
        double power = Math.pow(10, Math.floor(Math.log10(rough)));
        double fraction = rough / power;
        double nice = fraction <= 1 ? 1 : fraction <= 2 ? 2 : fraction <= 5 ? 5 : 10;
        return (float) (nice * power);
    }

    /** Number of gridlines from min to max inclusive. */
    public int tickCount() {
        return Math.round((max - min) / step) + 1;
    }

    public float tick(int index) {
        return min + step * index;
    }

    /** A gridline label: as many decimals as the step needs ("0.5", "20"). */
    public String label(float value, Locale locale) {
        int decimals = Math.max(0, (int) -Math.floor(Math.log10(step) + 1e-6));
        return String.format(locale, "%." + decimals + "f", value);
    }

    private static boolean isFinite(float f) {
        return !Float.isNaN(f) && !Float.isInfinite(f);
    }
}
