package com.ecopulse.rainwater;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RainwaterCalculatorTest {

    private final RainwaterCalculator calculator = new RainwaterCalculator();

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void knownExample_20mm_100m2_concrete_is1700Litres() {
        assertEquals(bd("1700.0"), calculator.harvestedLitres(bd("20"), bd("100"), RoofType.CONCRETE));
    }

    // 20 mm on 100 m2 = 2000 L before the runoff factor.
    @ParameterizedTest(name = "{0} -> {1} L")
    @CsvSource({"CONCRETE,1700.0", "METAL,1900.0", "TILE,1600.0", "OTHER,1400.0"})
    void eachRoofTypeUsesItsFactor(RoofType type, String expected) {
        assertEquals(bd(expected), calculator.harvestedLitres(bd("20"), bd("100"), type));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"CONCRETE,0.85", "METAL,0.95", "TILE,0.80", "OTHER,0.70"})
    void runoffFactors(RoofType type, String factor) {
        assertEquals(bd(factor), type.runoffFactor());
    }

    @Test
    void harvestedIsRoundedToOneDecimal() {
        // 12.34 x 10.5 x 0.85 = 110.1345
        assertEquals(bd("110.1"), calculator.harvestedLitres(bd("12.34"), bd("10.5"), RoofType.CONCRETE));
        // 1.25 x 1 x 0.95 = 1.1875
        assertEquals(bd("1.2"), calculator.harvestedLitres(bd("1.25"), bd("1"), RoofType.METAL));
    }

    @Test
    void zeroRainGivesZeroLitres() {
        assertEquals(bd("0.0"), calculator.harvestedLitres(bd("0"), bd("250"), RoofType.TILE));
    }

    // needed = harvested x 1.2, rounded UP to a standard size; exact sizes stay as they are.
    @ParameterizedTest(name = "harvested {0} L -> tank {1} L")
    @CsvSource({
            "0.0,500",
            "416.6,500",        // 499.92
            "416.7,1000",       // 500.04
            "1250.0,1500",      // exactly 1500
            "1250.1,2000",      // 1500.12
            "1700.0,3000",      // 2040
            "4166.6,5000",      // 4999.92
            "8333.4,20000",     // 10000.08, just over 10000
            "16666.6,20000",    // 19999.92
            "16666.7,30000",    // 20000.04 -> next multiple of 10000
            "25000.0,30000",    // exactly 30000
            "25000.1,40000"})   // 30000.12
    void tankSizeRounding(String harvested, int expectedTank) {
        assertEquals(expectedTank, calculator.suggestedTankLitres(bd(harvested)));
    }

    @Test
    void totalRainfallSumsDaysToTwoDecimals() {
        List<DailyRainfall> days = List.of(
                new DailyRainfall(LocalDate.of(2026, 12, 7), bd("5.1")),
                new DailyRainfall(LocalDate.of(2026, 12, 8), bd("0")),
                new DailyRainfall(LocalDate.of(2026, 12, 9), bd("14.9")));
        assertEquals(bd("20.00"), calculator.totalRainfallMm(days));
        assertEquals(bd("0.00"), calculator.totalRainfallMm(List.of()));
    }
}
