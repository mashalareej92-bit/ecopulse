package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every rule of the fit score, alone and combined. No Spring, no database. */
class FitScorerTest {

    private static final Set<Soil> LOAMY_SANDY = Set.of(Soil.LOAMY, Soil.SANDY);

    private static FitScorer.Conditions in(boolean now, FitScorer.Air air, Soil soil, RainOutlook.Level rain) {
        return new FitScorer.Conditions(now, air, soil, rain);
    }

    private static FitScorer.Result score(WaterNeed water, PollutionTolerance tolerance, Set<Soil> soils,
                                          FitScorer.Conditions c) {
        return FitScorer.score(water, tolerance, soils, c);
    }

    private static final FitScorer.Conditions NOTHING_KNOWN = in(true, null, null, null);

    // ---------- the base and the season ----------

    @Test
    void inSeasonWithNothingElseKnown_isGoodFit_withTheSeasonAsTheOnlyReason() {
        FitScorer.Result r = score(WaterNeed.MEDIUM, PollutionTolerance.MEDIUM, LOAMY_SANDY, NOTHING_KNOWN);

        assertEquals(70, r.score());
        assertEquals(FitVerdict.GOOD_FIT, r.verdict());
        assertEquals(java.util.List.of(FitReason.SEASON_NOW), r.reasons());
    }

    @Test
    void outOfSeason_nothingIsBetterThanPossible_evenWithAHighScore() {
        FitScorer.Result plain = score(WaterNeed.MEDIUM, PollutionTolerance.MEDIUM, LOAMY_SANDY,
                in(false, null, null, null));
        assertEquals(50, plain.score());
        assertEquals(FitVerdict.POSSIBLE, plain.verdict());
        assertEquals(java.util.List.of(FitReason.PLAN_AHEAD), plain.reasons());

        FitScorer.Result boosted = score(WaterNeed.MEDIUM, PollutionTolerance.HIGH, LOAMY_SANDY,
                in(false, FitScorer.Air.POLLUTED, Soil.SANDY, null));
        assertEquals(80, boosted.score());
        assertEquals(FitVerdict.POSSIBLE, boosted.verdict());
    }

    // ---------- air ----------

    @Test
    void pollutedAir_favoursTolerantSpecies_andPenalisesSensitiveOnes() {
        FitScorer.Conditions polluted = in(true, FitScorer.Air.POLLUTED, null, null);

        FitScorer.Result high = score(WaterNeed.LOW, PollutionTolerance.HIGH, Set.of(), polluted);
        assertEquals(85, high.score());
        assertEquals(FitReason.TOLERATES_POLLUTION, high.reasons().get(0));

        assertEquals(70, score(WaterNeed.LOW, PollutionTolerance.MEDIUM, Set.of(), polluted).score());

        FitScorer.Result low = score(WaterNeed.LOW, PollutionTolerance.LOW, Set.of(), polluted);
        assertEquals(35, low.score());
        assertEquals(FitVerdict.NOT_RECOMMENDED_NOW, low.verdict());
        assertEquals(FitReason.SENSITIVE_TO_POLLUTION, low.reasons().get(0));
    }

    @Test
    void cleanAirOrNoReading_hasNoEffect() {
        for (FitScorer.Air air : new FitScorer.Air[]{FitScorer.Air.CLEAN, null}) {
            for (PollutionTolerance t : PollutionTolerance.values()) {
                assertEquals(70, score(WaterNeed.LOW, t, Set.of(), in(true, air, null, null)).score());
            }
        }
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"GOOD,CLEAN", "MODERATE,CLEAN", "UNHEALTHY_SENSITIVE,POLLUTED", "UNHEALTHY,POLLUTED",
            "VERY_UNHEALTHY,POLLUTED", "HAZARDOUS,POLLUTED"})
    void airCategories_splitIntoCleanAndPolluted(AirQualityCategory category, FitScorer.Air expected) {
        assertEquals(expected, FitScorer.Air.of(category));
    }

    @Test
    void noAirCategory_isNotKnown() {
        assertNull(FitScorer.Air.of(null));
    }

    // ---------- soil ----------

    @Test
    void chosenSoil_thatSuits_scoresUp_thatDoesNotScoresDown() {
        FitScorer.Result suits = score(WaterNeed.LOW, PollutionTolerance.MEDIUM, LOAMY_SANDY,
                in(true, null, Soil.LOAMY, null));
        assertEquals(85, suits.score());
        assertEquals(FitReason.SUITS_SOIL, suits.reasons().get(0));

        FitScorer.Result poor = score(WaterNeed.LOW, PollutionTolerance.MEDIUM, LOAMY_SANDY,
                in(true, null, Soil.CLAY, null));
        assertEquals(50, poor.score());
        assertEquals(FitVerdict.POSSIBLE, poor.verdict());
        assertEquals(FitReason.POOR_SOIL_MATCH, poor.reasons().get(0));
    }

    @Test
    void noSoilChosen_orASpeciesWithUnknownSoils_hasNoSoilEffect() {
        assertEquals(70, score(WaterNeed.LOW, PollutionTolerance.MEDIUM, LOAMY_SANDY, in(true, null, null, null)).score());
        assertEquals(70, score(WaterNeed.LOW, PollutionTolerance.MEDIUM, Set.of(), in(true, null, Soil.CLAY, null)).score());
        assertEquals(70, score(WaterNeed.LOW, PollutionTolerance.MEDIUM, null, in(true, null, Soil.CLAY, null)).score());
    }

    // ---------- rain ----------

    @Test
    void dryWeek_penalisesHighWaterNeed_andSlightlyFavoursLow() {
        FitScorer.Conditions dry = in(true, null, null, RainOutlook.Level.DRY);

        FitScorer.Result high = score(WaterNeed.HIGH, PollutionTolerance.MEDIUM, Set.of(), dry);
        assertEquals(45, high.score());
        assertEquals(FitVerdict.POSSIBLE, high.verdict());
        assertEquals(FitReason.NEEDS_WATER_DRY_WEEK, high.reasons().get(0));

        assertEquals(70, score(WaterNeed.MEDIUM, PollutionTolerance.MEDIUM, Set.of(), dry).score());
        FitScorer.Result low = score(WaterNeed.LOW, PollutionTolerance.MEDIUM, Set.of(), dry);
        assertEquals(75, low.score());
        assertTrue(low.reasons().contains(FitReason.DROUGHT_HARDY));
    }

    @Test
    void wetWeek_isNeutralOrSlightlyPositive() {
        FitScorer.Conditions wet = in(true, null, null, RainOutlook.Level.WET);

        assertEquals(75, score(WaterNeed.HIGH, PollutionTolerance.MEDIUM, Set.of(), wet).score());
        assertEquals(75, score(WaterNeed.MEDIUM, PollutionTolerance.MEDIUM, Set.of(), wet).score());
        assertEquals(70, score(WaterNeed.LOW, PollutionTolerance.MEDIUM, Set.of(), wet).score());
        assertTrue(score(WaterNeed.HIGH, PollutionTolerance.MEDIUM, Set.of(), wet).reasons().contains(FitReason.RAIN_EXPECTED));
    }

    @Test
    void moderateRain_hasNoEffect() {
        for (WaterNeed need : WaterNeed.values()) {
            assertEquals(70, score(need, PollutionTolerance.MEDIUM, Set.of(), in(true, null, null, RainOutlook.Level.MODERATE)).score());
        }
    }

    // ---------- combinations ----------

    @Test
    void everythingBad_isNotRecommended_andShowsTheThreeBiggestReasons() {
        // sensitive species, polluted air, wrong soil, dry week and a thirsty species: 60 + 10 - 35 - 20 - 25
        FitScorer.Result r = score(WaterNeed.HIGH, PollutionTolerance.LOW, Set.of(Soil.SANDY),
                in(true, FitScorer.Air.POLLUTED, Soil.CLAY, RainOutlook.Level.DRY));

        assertEquals(-10, r.score());
        assertEquals(FitVerdict.NOT_RECOMMENDED_NOW, r.verdict());
        // The season reason always stays; the other slot goes to the biggest effects, biggest first.
        assertEquals(java.util.List.of(FitReason.SENSITIVE_TO_POLLUTION, FitReason.NEEDS_WATER_DRY_WEEK,
                FitReason.SEASON_NOW), r.reasons());
    }

    @Test
    void everythingGood_isGoodFit() {
        // tolerant species, polluted air, right soil, wet week: 60 + 10 + 15 + 15 + 5
        FitScorer.Result r = score(WaterNeed.MEDIUM, PollutionTolerance.HIGH, LOAMY_SANDY,
                in(true, FitScorer.Air.POLLUTED, Soil.LOAMY, RainOutlook.Level.WET));

        assertEquals(105, r.score());
        assertEquals(FitVerdict.GOOD_FIT, r.verdict());
        assertEquals(3, r.reasons().size());
        assertEquals(FitReason.SEASON_NOW, r.reasons().get(2));
    }

    @Test
    void goodAirMeansTolerantAndSensitiveSpeciesScoreTheSame() {
        FitScorer.Conditions clean = in(true, FitScorer.Air.CLEAN, null, null);
        assertEquals(score(WaterNeed.LOW, PollutionTolerance.HIGH, Set.of(), clean).score(),
                score(WaterNeed.LOW, PollutionTolerance.LOW, Set.of(), clean).score());
    }

    @Test
    void thereAreAlwaysBetweenOneAndThreeReasons() {
        for (boolean now : new boolean[]{true, false}) {
            for (FitScorer.Air air : new FitScorer.Air[]{null, FitScorer.Air.CLEAN, FitScorer.Air.POLLUTED}) {
                for (Soil soil : new Soil[]{null, Soil.SANDY, Soil.CLAY}) {
                    for (RainOutlook.Level rain : new RainOutlook.Level[]{null, RainOutlook.Level.DRY, RainOutlook.Level.WET}) {
                        for (WaterNeed need : WaterNeed.values()) {
                            for (PollutionTolerance tol : PollutionTolerance.values()) {
                                int n = score(need, tol, Set.of(Soil.SANDY), in(now, air, soil, rain)).reasons().size();
                                assertTrue(n >= 1 && n <= 3, "reasons: " + n);
                            }
                        }
                    }
                }
            }
        }
    }

    // ---------- verdict boundaries ----------

    @ParameterizedTest(name = "score {0}, in season {1} -> {2}")
    @CsvSource({"100,true,GOOD_FIT", "65,true,GOOD_FIT", "64,true,POSSIBLE", "40,true,POSSIBLE",
            "39,true,NOT_RECOMMENDED_NOW", "-10,true,NOT_RECOMMENDED_NOW",
            "100,false,POSSIBLE", "65,false,POSSIBLE", "40,false,POSSIBLE", "39,false,NOT_RECOMMENDED_NOW"})
    void verdictBoundaries(int score, boolean inSeason, FitVerdict expected) {
        assertEquals(expected, FitScorer.verdict(score, inSeason));
    }
}
