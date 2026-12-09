package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

/** Plain JVM test: chart positions follow real time, labels sit on round Pakistan clock times. */
public class TimeAxisTest {

    private static long t(String iso) { return Instant.parse(iso).toEpochMilli(); }

    @Test
    public void unevenReadingsAreSpacedByTime() {
        // 10:00, 10:10 and 12:00 UTC: the first two are close together.
        float[] f = TimeAxis.fractions(new long[]{t("2026-12-09T10:00:00Z"), t("2026-12-09T10:10:00Z"),
                t("2026-12-09T12:00:00Z")});
        assertEquals(0f, f[0], 0f);
        assertEquals(10f / 120f, f[1], 1e-6f);
        assertEquals(1f, f[2], 0f);
    }

    @Test
    public void oneReadingOrEqualTimesSitInTheMiddle() {
        float[] f = TimeAxis.fractions(new long[]{t("2026-12-09T10:00:00Z"), t("2026-12-09T10:00:00Z")});
        assertEquals(0.5f, f[0], 0f);
        assertEquals(0.5f, f[1], 0f);
    }

    @Test
    public void unreadableTimeBecomesNaNAndDoesNotMoveTheOthers() {
        float[] f = TimeAxis.fractions(new long[]{t("2026-12-09T10:00:00Z"), Long.MIN_VALUE,
                t("2026-12-09T12:00:00Z")});
        assertTrue(Float.isNaN(f[1]));
        assertEquals(1f, f[2], 0f);
        assertEquals(Long.MIN_VALUE, TimeAxis.millis("not a time"));
        assertEquals(Long.MIN_VALUE, TimeAxis.millis(null));
    }

    @Test
    public void twentyFourHoursGetsSixHourLabelsOnPakistanClockTimes() {
        // 2026-12-09 00:00 UTC = 5:00 AM PKT; 24 h later is 5:00 AM the next day.
        long[] times = {t("2026-12-09T00:00:00Z"), t("2026-12-09T12:00:00Z"), t("2026-12-10T00:00:00Z")};
        List<TimeAxis.Tick> ticks = TimeAxis.ticks(times, Locale.ENGLISH);
        assertEquals(4, ticks.size()); // 6 h steps: 6 AM, 12 PM, 6 PM, 12 AM (the next 6 AM is after the last reading)
        assertEquals("6 AM", ticks.get(0).label);
        assertEquals("12 PM", ticks.get(1).label);
        assertEquals("6 PM", ticks.get(2).label);
        assertEquals("12 AM", ticks.get(3).label);
        // 6 AM PKT is 1 hour after the first reading: 1/24 of the way.
        assertEquals(1f / 24f, ticks.get(0).fraction, 1e-5f);
    }

    @Test
    public void everyLabelIsInsideTheChart() {
        long[] times = {t("2026-12-09T03:17:00Z"), t("2026-12-09T20:41:00Z")};
        for (TimeAxis.Tick tick : TimeAxis.ticks(times, Locale.ENGLISH)) {
            assertTrue(tick.fraction >= 0f && tick.fraction <= 1f);
        }
    }

    @Test
    public void shortSpansGetTheirStartAndEnd() {
        List<TimeAxis.Tick> ticks = TimeAxis.ticks(new long[]{t("2026-12-09T08:00:00Z"),
                t("2026-12-09T08:30:00Z")}, Locale.ENGLISH);
        assertEquals(2, ticks.size());
        assertEquals("1:00 PM", ticks.get(0).label);
        assertEquals("1:30 PM", ticks.get(1).label);
    }

    @Test
    public void aSingleReadingHasOneLabelInTheMiddle() {
        List<TimeAxis.Tick> ticks = TimeAxis.ticks(new long[]{t("2026-12-09T08:00:00Z")}, Locale.ENGLISH);
        assertEquals(1, ticks.size());
        assertEquals(0.5f, ticks.get(0).fraction, 0f);
    }

    @Test
    public void noReadableTimesGiveNoLabels() {
        assertTrue(TimeAxis.ticks(new long[]{Long.MIN_VALUE}, Locale.ENGLISH).isEmpty());
        assertTrue(TimeAxis.ticks(new long[0], Locale.ENGLISH).isEmpty());
    }

    @Test
    public void thinningKeepsFirstAndLastAndSpreadsTheRest() {
        int[] kept = TimeAxis.thin(1000, 5);
        assertEquals(5, kept.length);
        assertEquals(0, kept[0]);
        assertEquals(999, kept[4]);
        assertTrue(kept[1] < kept[2] && kept[2] < kept[3]);
    }

    @Test
    public void fewPointsAreAllKept() {
        assertEquals(3, TimeAxis.thin(3, 120).length);
        assertEquals(0, TimeAxis.thin(0, 120).length);
    }
}
