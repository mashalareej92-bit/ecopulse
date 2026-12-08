package com.ecopulse.app.ui.common;

/**
 * Size arithmetic for shrinking images. Plain Java (no Bitmap), so it is unit-tested on the JVM;
 * BitmapUtils does the actual decoding with these numbers.
 */
public final class ImageDownscale {

    private ImageDownscale() { }

    /**
     * BitmapFactory inSampleSize: the largest power of two that still leaves the longest side
     * at least maxSide, so the decode is cheap but nothing is lost before the exact scale step.
     * Returns 1 for images that are already small or have invalid sizes.
     */
    public static int calculateInSampleSize(int width, int height, int maxSide) {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1;
        int longest = Math.max(width, height);
        int sample = 1;
        while (longest / (sample * 2) >= maxSide) {
            sample *= 2;
        }
        return sample;
    }

    /**
     * {width, height} scaled down so the longest side is at most maxSide, keeping the aspect
     * ratio (each side at least 1 px). Images already small enough keep their size.
     */
    public static int[] scaledSize(int width, int height, int maxSide) {
        if (width <= 0 || height <= 0 || maxSide <= 0) return new int[]{Math.max(width, 0), Math.max(height, 0)};
        int longest = Math.max(width, height);
        if (longest <= maxSide) return new int[]{width, height};
        double scale = (double) maxSide / longest;
        int w = Math.max(1, (int) Math.round(width * scale));
        int h = Math.max(1, (int) Math.round(height * scale));
        // Rounding must never push the longest side past the limit.
        return new int[]{Math.min(w, maxSide), Math.min(h, maxSide)};
    }
}
