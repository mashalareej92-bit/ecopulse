package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.Test;

/** Plain JVM test of the line chart's y axis. */
public class ChartScaleTest {

    private static final float EPS = 1e-4f;

    @Test
    public void niceStep_isOneTwoOrFiveTimesAPowerOfTen() {
        assertEquals(1f, ChartScale.niceStep(0.7f), EPS);
        assertEquals(2f, ChartScale.niceStep(1.3f), EPS);
        assertEquals(5f, ChartScale.niceStep(3f), EPS);
        assertEquals(10f, ChartScale.niceStep(7f), EPS);
        assertEquals(50f, ChartScale.niceStep(41f), EPS);
        assertEquals(0.2f, ChartScale.niceStep(0.15f), EPS);
        assertEquals(1f, ChartScale.niceStep(0f), EPS);
        assertEquals(1f, ChartScale.niceStep(Float.NaN), EPS);
    }

    @Test
    public void pm25Range_coversTheDataWithRoundEnds() {
        ChartScale s = ChartScale.of(18.4f, 77.9f);
        assertTrue(s.min <= 18.4f && s.max >= 77.9f);
        assertEquals(20f, s.step, EPS);
        assertEquals(0f, s.min, EPS);
        assertEquals(100f, s.max, EPS);
        assertEquals(6, s.tickCount());
        assertEquals("40", s.label(s.tick(2), Locale.US));
    }

    @Test
    public void phRange_doesNotStartAtZero_andKeepsADecimal() {
        ChartScale s = ChartScale.of(6.9f, 8.1f);
        assertTrue(s.min > 6f && s.min <= 6.9f);
        assertTrue(s.max >= 8.1f && s.max < 9f);
        assertEquals(0.5f, s.step, EPS);
        assertEquals("6.5", s.label(s.min, Locale.US));
    }

    @Test
    public void nonNegativeData_neverGetsANegativeAxis() {
        assertEquals(0f, ChartScale.of(0.2f, 4f).min, EPS);
        assertEquals(0f, ChartScale.of(0f, 0f).min, EPS);
    }

    @Test
    public void flatLine_stillHasHeight() {
        ChartScale s = ChartScale.of(300f, 300f);
        assertTrue(s.max > 300f);
        assertTrue(s.min < 300f);
    }

    @Test
    public void noData_isZeroToOne_andSwappedBoundsWork() {
        ChartScale none = ChartScale.of(Float.NaN, Float.NaN);
        assertEquals(0f, none.min, EPS);
        assertEquals(1f, none.max, EPS);
        ChartScale swapped = ChartScale.of(80f, 20f);
        assertTrue(swapped.min <= 20f && swapped.max >= 80f);
    }
}
