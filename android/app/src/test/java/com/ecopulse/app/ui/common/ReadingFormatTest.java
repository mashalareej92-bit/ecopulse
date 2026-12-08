package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

/** Plain JVM test of the Air / Water formatting helpers. */
public class ReadingFormatTest {

    @Test
    public void numbers_useHalfUpRounding() {
        assertEquals("42.4", ReadingFormat.oneDecimal(42.35, Locale.US));
        assertEquals("96", ReadingFormat.wholeNumber(95.6, Locale.US));
        assertEquals("155", ReadingFormat.wholeNumber(154.5, Locale.US));
    }

    @Test
    public void bullets_onePerLine_skippingBlanks() {
        assertEquals("• Acceptable for most people.\n• Limit long exertion.",
                ReadingFormat.bullets(Arrays.asList("Acceptable for most people.", "  ", null,
                        " Limit long exertion. ")));
        assertEquals("", ReadingFormat.bullets(Collections.emptyList()));
        assertEquals("", ReadingFormat.bullets(null));
    }

    @Test
    public void values_keepTheReadingOrder() {
        assertArrayEquals(new float[]{1.5f, 2f, 3.25f},
                ReadingFormat.values(Arrays.asList(1.5, 2.0, 3.25), Double::doubleValue), 0f);
    }

    @Test
    public void timeLabels_firstMiddleLast_inPakistanTime() {
        List<String> times = Arrays.asList(
                "2026-12-08T00:00:00Z", "2026-12-08T01:00:00Z", "2026-12-08T02:00:00Z",
                "2026-12-08T03:00:00Z", "2026-12-08T04:30:00Z");
        List<String> labels = ReadingFormat.timeLabels(times, t -> t, Locale.US);
        assertEquals(Arrays.asList("5:00 AM", "", "7:00 AM", "", "9:30 AM"), labels);
    }

    @Test
    public void timeLabels_singleAndUnreadable() {
        assertEquals(Collections.singletonList("1:32 PM"),
                ReadingFormat.timeLabels(Collections.singletonList("2026-12-08T08:32:48.634504Z"), t -> t, Locale.US));
        assertEquals(Arrays.asList("", ""),
                ReadingFormat.timeLabels(Arrays.asList("bad", null), t -> t, Locale.US));
        assertTrue(ReadingFormat.timeLabels(Collections.<String>emptyList(), t -> t, Locale.US).isEmpty());
    }

    @Test
    public void range_acrossSeries_ignoringNaN() {
        assertArrayEquals(new float[]{-1f, 9f},
                ReadingFormat.range(new float[]{3f, Float.NaN, 9f}, new float[]{-1f, 4f}), 0f);
        float[] none = ReadingFormat.range(new float[]{Float.NaN}, new float[0]);
        assertTrue(Float.isNaN(none[0]) && Float.isNaN(none[1]));
    }
}
