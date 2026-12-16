package com.ecopulse.app.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.RainOutlookDto;
import com.google.gson.Gson;

import org.junit.Test;

/** Plain JVM test: the Home gauge marker and the Rain card's choice between an outlook and an action. */
public class HomeV2LogicTest {

    private static RainOutlookDto outlook(String level, double mm) {
        return new Gson().fromJson("{\"level\":\"" + level + "\",\"totalRainMm7d\":" + mm + "}", RainOutlookDto.class);
    }

    @Test
    public void markerStaysInsideTheSegmentOfItsCategory() {
        float good = AirGauge.fraction(4.5, "GOOD");
        assertTrue(good > 0f && good < 1f / 6f);
        float unhealthy = AirGauge.fraction(90, "UNHEALTHY");
        assertTrue(unhealthy > 3f / 6f && unhealthy < 4f / 6f);
    }

    @Test
    public void markerMovesRightAsTheReadingGetsWorse() {
        assertTrue(AirGauge.fraction(5, "GOOD") < AirGauge.fraction(20, "MODERATE"));
        assertTrue(AirGauge.fraction(20, "MODERATE") < AirGauge.fraction(40, "UNHEALTHY_SENSITIVE"));
        assertTrue(AirGauge.fraction(40, "UNHEALTHY_SENSITIVE") < AirGauge.fraction(80, "UNHEALTHY"));
        assertTrue(AirGauge.fraction(80, "UNHEALTHY") < AirGauge.fraction(150, "VERY_UNHEALTHY"));
        assertTrue(AirGauge.fraction(150, "VERY_UNHEALTHY") < AirGauge.fraction(300, "HAZARDOUS"));
    }

    @Test
    public void bandEdgesLandOnSegmentEdges() {
        assertEquals(0f, AirGauge.fraction(0, "GOOD"), 1e-6f);
        assertEquals(1f / 6f, AirGauge.fraction(9.0, "GOOD"), 1e-6f);
        assertEquals(2f / 6f, AirGauge.fraction(35.5, "UNHEALTHY_SENSITIVE"), 1e-6f);
        assertEquals(1f, AirGauge.fraction(325, "HAZARDOUS"), 1e-6f);
    }

    @Test
    public void aValueOutsideItsCategoryBandIsHeldAtTheSegmentEdge() {
        // The category can come from PM10: PM2.5 may be lower than the band.
        assertEquals(3f / 6f, AirGauge.fraction(10, "UNHEALTHY"), 1e-6f);
        assertEquals(1f, AirGauge.fraction(1000, "HAZARDOUS"), 1e-6f);
    }

    @Test
    public void noMarkerForAnUnknownCategoryOrNumber() {
        assertTrue(Float.isNaN(AirGauge.fraction(10, "WEIRD")));
        assertTrue(Float.isNaN(AirGauge.fraction(10, null)));
        assertTrue(Float.isNaN(AirGauge.fraction(Double.NaN, "GOOD")));
        assertEquals(6, AirGauge.segments());
    }

    @Test
    public void knownRainLevelsShowTheOutlook() {
        HomeRainCard wet = HomeRainCard.of(outlook("WET", 42.4));
        assertEquals(HomeRainCard.Kind.OUTLOOK, wet.kind);
        assertEquals(0, wet.level);
        assertEquals(42.4, wet.mm, 0.0);
        assertEquals(1, HomeRainCard.of(outlook("MODERATE", 5)).level);
        assertEquals(2, HomeRainCard.of(outlook("DRY", 0)).level);
    }

    @Test
    public void noOutlookOrAnUnknownLevelIsAnActionCardNotInventedData() {
        assertEquals(HomeRainCard.Kind.ACTION, HomeRainCard.of(null).kind);
        assertEquals(HomeRainCard.Kind.ACTION, HomeRainCard.of(outlook("STORMY", 99)).kind);
        assertEquals(HomeRainCard.Kind.ACTION,
                HomeRainCard.of(new Gson().fromJson("{}", RainOutlookDto.class)).kind);
    }

    @Test
    public void aNegativeRainTotalIsShownAsZero() {
        assertEquals(0.0, HomeRainCard.of(outlook("DRY", -3)).mm, 0.0);
    }
}
