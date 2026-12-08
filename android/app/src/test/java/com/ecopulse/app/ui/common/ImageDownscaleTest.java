package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Plain JVM test of the size arithmetic used before decoding and uploading photos. */
public class ImageDownscaleTest {

    private static final int MAX = 1600;

    // ---------- inSampleSize: largest power of 2 that keeps the longest side >= MAX ----------

    @Test public void smallImage_isNotSampled() { assertEquals(1, ImageDownscale.calculateInSampleSize(800, 600, MAX)); }
    @Test public void exactlyMax_isNotSampled() { assertEquals(1, ImageDownscale.calculateInSampleSize(1600, 1200, MAX)); }
    @Test public void justUnderTwiceMax_isNotSampled() { assertEquals(1, ImageDownscale.calculateInSampleSize(3199, 2000, MAX)); }
    @Test public void twiceMax_isSampledBy2() { assertEquals(2, ImageDownscale.calculateInSampleSize(3200, 2400, MAX)); }
    @Test public void phoneCamera4000x3000_isSampledBy2() { assertEquals(2, ImageDownscale.calculateInSampleSize(4000, 3000, MAX)); }
    @Test public void twelveThousandWide_isSampledBy4() { assertEquals(4, ImageDownscale.calculateInSampleSize(12000, 9000, MAX)); }
    @Test public void portrait_usesTheLongestSide() { assertEquals(2, ImageDownscale.calculateInSampleSize(3000, 4000, MAX)); }

    @Test
    public void invalidSizes_giveSampleOne() {
        assertEquals(1, ImageDownscale.calculateInSampleSize(0, 100, MAX));
        assertEquals(1, ImageDownscale.calculateInSampleSize(-1, -1, MAX));
        assertEquals(1, ImageDownscale.calculateInSampleSize(4000, 3000, 0));
    }

    @Test
    public void sampledImage_isNeverSmallerThanMax() {
        int[][] sizes = {{1601, 10}, {3200, 1}, {6400, 4800}, {5000, 5000}, {100000, 3}};
        for (int[] s : sizes) {
            int sample = ImageDownscale.calculateInSampleSize(s[0], s[1], MAX);
            assertTrue(Math.max(s[0], s[1]) / sample >= MAX);
            assertEquals(0, sample & (sample - 1)); // power of two
        }
    }

    // ---------- scaledSize: longest side at most MAX, aspect ratio kept ----------

    @Test public void small_keepsItsSize() { assertArrayEquals(new int[]{800, 600}, ImageDownscale.scaledSize(800, 600, MAX)); }
    @Test public void exactlyMax_keepsItsSize() { assertArrayEquals(new int[]{1600, 900}, ImageDownscale.scaledSize(1600, 900, MAX)); }
    @Test public void landscape_isScaledToMaxWidth() { assertArrayEquals(new int[]{1600, 1200}, ImageDownscale.scaledSize(2000, 1500, MAX)); }
    @Test public void portrait_isScaledToMaxHeight() { assertArrayEquals(new int[]{1200, 1600}, ImageDownscale.scaledSize(3000, 4000, MAX)); }
    @Test public void square() { assertArrayEquals(new int[]{1600, 1600}, ImageDownscale.scaledSize(5000, 5000, MAX)); }
    @Test public void veryThin_keepsAtLeastOnePixel() { assertArrayEquals(new int[]{1600, 1}, ImageDownscale.scaledSize(100000, 3, MAX)); }

    @Test
    public void roundingNeverExceedsMax() {
        for (int w = 1601; w < 1700; w++) {
            int[] size = ImageDownscale.scaledSize(w, w - 1, MAX);
            assertTrue(size[0] <= MAX && size[1] <= MAX);
        }
    }
}
