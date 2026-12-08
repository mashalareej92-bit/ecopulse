package com.ecopulse.plantation;

import java.time.LocalDate;
import java.time.Month;

/**
 * The Pakistani tree-planting seasons: SPRING is 1 February to 30 April, MONSOON is 1 July to 30 September.
 * Outside them the next one is returned. Plain Java; the caller supplies the date (Pakistan time).
 */
public final class SeasonResolver {

    /** The season to recommend, and whether the date is inside it. */
    public record PlantingSeason(Season season, boolean now) {
    }

    private SeasonResolver() {
    }

    /** The current season, or the next one when the date is between seasons. */
    public static PlantingSeason resolve(LocalDate date) {
        Month month = date.getMonth();
        Season season = month.getValue() >= Month.MAY.getValue() && month.getValue() <= Month.SEPTEMBER.getValue()
                ? Season.MONSOON
                : Season.SPRING;
        return new PlantingSeason(season, isPlantingTime(season, date));
    }

    /** Whether the date falls inside the given season. */
    public static boolean isPlantingTime(Season season, LocalDate date) {
        int month = date.getMonthValue();
        return month >= first(season).getValue() && month <= last(season).getValue();
    }

    public static Month first(Season season) {
        return season == Season.SPRING ? Month.FEBRUARY : Month.JULY;
    }

    public static Month last(Season season) {
        return season == Season.SPRING ? Month.APRIL : Month.SEPTEMBER;
    }
}
