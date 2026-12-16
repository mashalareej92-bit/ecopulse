package com.ecopulse.app.ui.splash;

/**
 * When each part of the splash happens, as functions of the overall progress (0 to 1 over about 2.7 seconds).
 * Plain Java, unit tested: every curve is 0 before its window, 1 after it, and never goes backwards.
 */
public final class SplashTimeline {

    /** The whole animation. */
    public static final long DURATION_MS = 2700;
    /** With "remove animations": one still frame for this long, then on. */
    public static final long STILL_MS = 700;
    /** The horizon, as a fraction of the screen height, and where the soil of the sprout is. */
    public static final float GROUND = 0.56f;
    public static final float SOIL = 0.655f;

    // Windows in progress units: sunrise, hills, skyline, flow lines, droplet, ripple, sprout, brand.
    static final float[] SUNRISE = {0.00f, 0.45f};
    static final float[] LANDSCAPE = {0.04f, 0.38f};
    static final float[] SKYLINE = {0.16f, 0.50f};
    static final float[] FLOW = {0.10f, 0.36f};
    static final float[] DROPLET = {0.38f, 0.52f};
    static final float[] RIPPLE = {0.52f, 0.64f};
    static final float[] SPROUT = {0.54f, 0.74f};
    static final float[] BRAND = {0.72f, 0.92f};
    static final float[] TAGLINE = {0.80f, 0.98f};

    private SplashTimeline() { }

    static float window(float progress, float[] w) {
        if (progress <= w[0]) return 0f;
        if (progress >= w[1]) return 1f;
        float t = (progress - w[0]) / (w[1] - w[0]);
        return t * t * (3f - 2f * t); // smoothstep: eases in and out, calm
    }

    public static float sunrise(float p) { return window(p, SUNRISE); }
    public static float landscape(float p) { return window(p, LANDSCAPE); }
    public static float skyline(float p) { return window(p, SKYLINE); }
    public static float droplet(float p) { return window(p, DROPLET); }
    public static float ripple(float p) { return window(p, RIPPLE); }
    public static float sprout(float p) { return window(p, SPROUT); }
    public static float brand(float p) { return window(p, BRAND); }
    public static float tagline(float p) { return window(p, TAGLINE); }

    /** How visible the air-flow lines are: they fade in early and stay faint (never above 1). */
    public static float flow(float p) { return window(p, FLOW); }

    /** How far the lines have drifted, in screens; grows steadily and slowly. */
    public static float drift(float p) { return Math.max(0f, Math.min(1f, p)) * 0.6f; }
}
