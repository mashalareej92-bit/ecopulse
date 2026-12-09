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

    /**
     * ASSUMPTION, not a standard: litres one person uses per day for NON-DRINKING household needs (washing,
     * cleaning, toilet flushing, garden), which is what stored rainwater is for. Real use varies a lot with
     * habits and the house. Stated to the user in the API's sizingNote and in the app.
     */
    public static final int LITRES_PER_PERSON_PER_DAY = 100;
    /** Days of household use the tank should cover when the request does not say. */
    public static final int DEFAULT_STORAGE_DAYS = 14;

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
        return roundUpToStandardTank(harvestedLitres.multiply(TANK_MARGIN));
    }

    /** The smallest common tank size that holds {@code needed} litres (above 20000 L: next multiple of 10000). */
    public int roundUpToStandardTank(BigDecimal needed) {
        for (int size : STANDARD_TANKS) {
            if (needed.compareTo(BigDecimal.valueOf(size)) <= 0) {
                return size;
            }
        }
        return needed.divide(LARGE_STEP, 0, RoundingMode.CEILING).multiply(LARGE_STEP).intValueExact();
    }

    /**
     * Tank size for a household. The tank never needs to hold more than the household uses in {@code storageDays}
     * days, so the exact figure is the smaller of "rainwater collected plus the 20% margin" and
     * "people x litres per person per day x storage days". The recommended size is that figure rounded UP to a
     * common tank size, so it can be a little above the cap.
     */
    public HouseholdSizing sizeForHousehold(BigDecimal harvestedLitres, int householdSize, int storageDays) {
        int demand = householdSize * LITRES_PER_PERSON_PER_DAY;
        BigDecimal daysCovered = harvestedLitres.divide(BigDecimal.valueOf(demand), 1, RoundingMode.HALF_UP);
        BigDecimal wanted = harvestedLitres.multiply(TANK_MARGIN);
        BigDecimal cap = BigDecimal.valueOf((long) demand * storageDays);
        boolean capApplied = wanted.compareTo(cap) > 0;
        BigDecimal exact = (capApplied ? cap : wanted).setScale(1, RoundingMode.HALF_UP);
        int recommended = roundUpToStandardTank(exact);
        return new HouseholdSizing(LITRES_PER_PERSON_PER_DAY, demand, daysCovered, exact, recommended, capApplied,
                note(harvestedLitres, storageDays, capApplied, demand));
    }

    /** Why the tank is the size it is. The days covered and the assumption are separate response fields. */
    private static String note(BigDecimal harvested, int storageDays, boolean capApplied, int demand) {
        if (harvested.signum() == 0) {
            return "No rain is expected, so the roof would collect nothing. The smallest common tank size is shown.";
        }
        return capApplied
                ? "The tank is limited to " + storageDays + " days of household use (" + (long) demand * storageDays
                        + " L), then rounded up to a common size."
                : "The tank is the rainwater collected plus a 20% margin, rounded up to a common size.";
    }
}
