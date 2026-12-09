package com.ecopulse.rainwater;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The household tank sizing, with no Spring and no database. */
class RainwaterSizingTest {

    private final RainwaterCalculator calculator = new RainwaterCalculator();

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    @Test
    void theAssumptionsAreNamed() {
        assertEquals(100, RainwaterCalculator.LITRES_PER_PERSON_PER_DAY);
        assertEquals(14, RainwaterCalculator.DEFAULT_STORAGE_DAYS);
    }

    @Test
    void demand_isPeopleTimes100() {
        assertEquals(400, calculator.sizeForHousehold(bd("5000"), 4, 14).demandLitresPerDay());
        assertEquals(100, calculator.sizeForHousehold(bd("5000"), 1, 14).demandLitresPerDay());
        assertEquals(5000, calculator.sizeForHousehold(bd("5000"), 50, 14).demandLitresPerDay());
    }

    @Test
    void smallHousehold_theCapApplies() {
        // 1 person, 14 days: 1400 L is all it will use. 5000 L collected would give 6000 L, which is too much.
        HouseholdSizing s = calculator.sizeForHousehold(bd("5000.0"), 1, 14);

        assertTrue(s.capApplied());
        assertEquals(bd("1400.0"), s.exactTankLitres());
        assertEquals(1500, s.recommendedTankLitres());          // rounded up, so just above the cap
        assertEquals(bd("50.0"), s.daysCovered());               // 5000 / 100
        assertTrue(s.note().contains("limited to 14 days of household use (1400 L)"), s.note());
    }

    @Test
    void largeHousehold_theCapDoesNotApply() {
        // 50 people use 70000 L in 14 days; 3000 L collected plus 20% is 3600 L, well under that.
        HouseholdSizing s = calculator.sizeForHousehold(bd("3000.0"), 50, 14);

        assertFalse(s.capApplied());
        assertEquals(bd("3600.0"), s.exactTankLitres());
        assertEquals(5000, s.recommendedTankLitres());
        assertEquals(bd("0.6"), s.daysCovered());                // 3000 / 5000
        assertTrue(s.note().contains("plus a 20% margin"), s.note());
    }

    @Test
    void theCapIsAppliedOnlyWhenTheMarginedFigureIsOverIt() {
        // 1000 L x 1.2 = 1200 L = 2 people x 100 x 6 days exactly: not over, so not capped.
        HouseholdSizing equal = calculator.sizeForHousehold(bd("1000.0"), 2, 6);
        assertFalse(equal.capApplied());
        assertEquals(bd("1200.0"), equal.exactTankLitres());

        HouseholdSizing over = calculator.sizeForHousehold(bd("1000.0"), 2, 5);   // cap 1000 < 1200
        assertTrue(over.capApplied());
        assertEquals(bd("1000.0"), over.exactTankLitres());
        assertEquals(1000, over.recommendedTankLitres());
    }

    @Test
    void daysCovered_isRoundedToOneDecimal() {
        // 12345.6 / 400 = 30.864
        assertEquals(bd("30.9"), calculator.sizeForHousehold(bd("12345.6"), 4, 14).daysCovered());
        // 0.05 days rounds half up to 0.1
        assertEquals(bd("0.1"), calculator.sizeForHousehold(bd("5.0"), 1, 14).daysCovered());
        assertEquals(bd("0.0"), calculator.sizeForHousehold(bd("4.9"), 1, 14).daysCovered());
    }

    @ParameterizedTest(name = "{0} L needed -> {1} L tank")
    @CsvSource({"0,500", "500,500", "500.1,1000", "1000,1000", "1000.1,1500", "1500,1500", "1500.1,2000",
            "2000,2000", "2000.1,3000", "3000,3000", "3000.1,5000", "5000,5000", "5000.1,10000",
            "10000,10000", "10000.1,20000", "20000,20000", "20000.1,30000", "30000.1,40000"})
    void roundsUpToACommonTankSize(String needed, int tank) {
        assertEquals(tank, calculator.roundUpToStandardTank(bd(needed)));
    }

    @Test
    void theExistingSuggestedTankIsUnchanged() {
        // 2000 L x 1.2 = 2400 L -> 3000 L, as before the household sizing existed.
        assertEquals(3000, calculator.suggestedTankLitres(bd("2000.0")));
        assertEquals(500, calculator.suggestedTankLitres(bd("0.0")));
        assertEquals(20000, calculator.suggestedTankLitres(bd("16666.0")));   // 19999.2
        assertEquals(30000, calculator.suggestedTankLitres(bd("16667.0")));   // 20000.4
    }

    @Test
    void noRain_showsTheSmallestTank() {
        HouseholdSizing s = calculator.sizeForHousehold(bd("0.0"), 3, 14);

        assertEquals(bd("0.0"), s.daysCovered());
        assertEquals(500, s.recommendedTankLitres());
        assertTrue(s.note().contains("No rain is expected"), s.note());
    }

    @Test
    void theNoteExplainsTheSizing_andTheAssumptionTravelsAsAField() {
        HouseholdSizing four = calculator.sizeForHousehold(bd("800.0"), 4, 14);

        assertEquals("The tank is the rainwater collected plus a 20% margin, rounded up to a common size.", four.note());
        assertEquals(100, four.litresPerPersonPerDay());
        assertEquals("The tank is limited to 3 days of household use (300 L), then rounded up to a common size.",
                calculator.sizeForHousehold(bd("5000.0"), 1, 3).note());
    }

    @Test
    void storageDays_boundsBehaveAtTheEdges() {
        // 1 day: cap = 400 L for 4 people. 60 days: cap = 24000 L.
        assertEquals(bd("400.0"), calculator.sizeForHousehold(bd("5000.0"), 4, 1).exactTankLitres());
        assertEquals(500, calculator.sizeForHousehold(bd("5000.0"), 4, 1).recommendedTankLitres());
        assertEquals(bd("6000.0"), calculator.sizeForHousehold(bd("5000.0"), 4, 60).exactTankLitres());
        assertEquals(bd("24000.0"), calculator.sizeForHousehold(bd("50000.0"), 4, 60).exactTankLitres());
        assertEquals(30000, calculator.sizeForHousehold(bd("50000.0"), 4, 60).recommendedTankLitres());
    }
}
