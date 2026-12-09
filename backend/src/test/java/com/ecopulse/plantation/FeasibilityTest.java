package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The area summary: its level, its sentence, and what it says it did not consider. */
class FeasibilityTest {

    @Test
    void inSeasonWithGoodConditions_isAGoodTime() {
        Feasibility f = Feasibility.of(Season.SPRING, true, true, AirQualityCategory.MODERATE,
                RainOutlook.Level.WET, null);

        assertEquals(Feasibility.Level.GOOD_TIME, f.level());
        assertEquals("Good time to plant: spring season, rain expected this week, air quality Moderate.", f.summary());
        assertTrue(f.homeStationUsed() && f.airQualityUsed() && f.rainOutlookUsed());
        assertFalse(f.soilUsed());
    }

    @Test
    void inSeasonButPollutedOrDry_isCaution() {
        assertEquals(Feasibility.Level.CAUTION, Feasibility.of(Season.MONSOON, true, true,
                AirQualityCategory.UNHEALTHY, RainOutlook.Level.MODERATE, null).level());
        Feasibility dry = Feasibility.of(Season.MONSOON, true, true, AirQualityCategory.GOOD,
                RainOutlook.Level.DRY, null);
        assertEquals(Feasibility.Level.CAUTION, dry.level());
        assertTrue(dry.summary().startsWith("Plant with care: monsoon season"), dry.summary());
        assertTrue(dry.summary().contains("a dry week ahead"), dry.summary());
    }

    @Test
    void outOfSeason_isPlanAhead_withTheMonths() {
        Feasibility f = Feasibility.of(Season.SPRING, false, true, AirQualityCategory.GOOD, RainOutlook.Level.DRY, null);

        assertEquals(Feasibility.Level.PLAN_AHEAD, f.level());
        assertTrue(f.summary().startsWith("Plan ahead: not planting season yet (spring planting runs February to April)"),
                f.summary());
    }

    @Test
    void noHomeStation_saysAirAndRainWereNotConsidered() {
        Feasibility f = Feasibility.of(Season.SPRING, true, false, null, null, null);

        assertEquals(Feasibility.Level.GOOD_TIME, f.level());
        assertFalse(f.homeStationUsed() || f.airQualityUsed() || f.rainOutlookUsed());
        assertTrue(f.summary().contains("no home station is set"), f.summary());
    }

    @Test
    void missingAirOrRain_isSaidPlainly() {
        assertTrue(Feasibility.of(Season.SPRING, true, true, null, RainOutlook.Level.WET, null).summary()
                .contains("No recent air reading was available"));
        assertTrue(Feasibility.of(Season.SPRING, true, true, AirQualityCategory.GOOD, null, null).summary()
                .contains("rain forecast was not available"));
        assertTrue(Feasibility.of(Season.SPRING, true, true, null, null, null).summary()
                .contains("No air or rain data was available"));
    }

    @Test
    void aChosenSoilIsMentioned_andFlagged() {
        Feasibility f = Feasibility.of(Season.SPRING, true, false, null, null, Soil.CLAY);

        assertTrue(f.soilUsed());
        assertTrue(f.summary().contains("clay soil chosen"), f.summary());
    }
}
