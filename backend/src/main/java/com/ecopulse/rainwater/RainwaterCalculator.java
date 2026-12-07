package com.ecopulse.rainwater;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The rainwater arithmetic, kept free of Spring and the database so it is easy to unit-test.
 * Harvested water (L) = Rainfall (mm) x Roof area (m2) x Runoff factor (1 mm on 1 m2 = 1 L).
 */
public class RainwaterCalculator {

    /** Common household tank sizes in litres, smallest first. */
    static final int[] STANDARD_TANKS = {500, 1000, 1500, 2000, 3000, 5000, 10000, 20000};

    private static final BigDecimal TANK_MARGIN = new BigDecimal("1.2");
    private static final BigDecimal LARGE_STEP = BigDecimal.valueOf(10000);

    /** Sum of the daily values, rounded to 2 decimals (the rainfall_mm column's scale). */
    public BigDecimal totalRainfallMm(List<DailyRainfall> days) {
        return days.stream()
                .map(DailyRainfall::mm)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Rainfall x area x runoff factor, rounded to 1 decimal. */
    public BigDecimal harvestedLitres(BigDecimal rainfallMm, BigDecimal roofAreaM2, RoofType roofType) {
        return rainfallMm.multiply(roofAreaM2)
                .multiply(roofType.runoffFactor())
                .setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * Harvested litres plus a 20% margin, rounded UP to the next standard tank size,
     * or above 20000 L to the next multiple of 10000.
     */
    public int suggestedTankLitres(BigDecimal harvestedLitres) {
        BigDecimal needed = harvestedLitres.multiply(TANK_MARGIN);
        for (int size : STANDARD_TANKS) {
            if (needed.compareTo(BigDecimal.valueOf(size)) <= 0) {
                return size;
            }
        }
        return needed.divide(LARGE_STEP, 0, RoundingMode.CEILING).multiply(LARGE_STEP).intValueExact();
    }
}
