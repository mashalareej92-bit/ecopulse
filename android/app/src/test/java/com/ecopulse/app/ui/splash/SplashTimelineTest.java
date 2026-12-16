package com.ecopulse.app.ui.splash;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Plain JVM test: the splash timeline is ordered, bounded and never runs backwards. */
public class SplashTimelineTest {

    private interface Curve { float at(float p); }

    private static final Curve[] CURVES = {SplashTimeline::sunrise, SplashTimeline::landscape,
            SplashTimeline::skyline, SplashTimeline::flow, SplashTimeline::droplet, SplashTimeline::ripple,
            SplashTimeline::sprout, SplashTimeline::brand, SplashTimeline::tagline};

    @Test
    public void everyPartStartsHiddenAndEndsComplete() {
        for (Curve c : CURVES) {
            assertEquals(0f, c.at(0f), 0f);
            assertEquals(1f, c.at(1f), 0f);
        }
    }

    @Test
    public void everyPartStaysBetweenZeroAndOneAndNeverGoesBackwards() {
        for (Curve c : CURVES) {
            float last = 0f;
            for (int i = 0; i <= 200; i++) {
                float v = c.at(i / 200f);
                assertTrue(v >= 0f && v <= 1f);
                assertTrue(v >= last);
                last = v;
            }
        }
    }

    @Test
    public void thePartsHappenInTheDescribedOrder() {
        // At 30% the sun is well up, the droplet has not started; at 60% the sprout is growing, the brand is not in.
        assertTrue(SplashTimeline.sunrise(0.30f) > 0.5f);
        assertEquals(0f, SplashTimeline.droplet(0.30f), 0f);
        assertTrue(SplashTimeline.sprout(0.60f) > 0f && SplashTimeline.sprout(0.60f) < 1f);
        assertEquals(0f, SplashTimeline.brand(0.60f), 0f);
        // The brand comes only after the leaf has grown, and the tagline after the name.
        assertTrue(SplashTimeline.sprout(0.74f) == 1f);
        assertTrue(SplashTimeline.brand(0.85f) > SplashTimeline.tagline(0.85f));
    }

    @Test
    public void overallTimingIsCalm() {
        assertTrue(SplashTimeline.DURATION_MS >= 2500 && SplashTimeline.DURATION_MS <= 3000);
        assertTrue(SplashTimeline.STILL_MS < 1000);
    }

    @Test
    public void driftIsBoundedAndSteady() {
        assertEquals(0f, SplashTimeline.drift(0f), 0f);
        assertTrue(SplashTimeline.drift(1f) <= 1f);
        assertTrue(SplashTimeline.drift(0.6f) > SplashTimeline.drift(0.3f));
    }
}
