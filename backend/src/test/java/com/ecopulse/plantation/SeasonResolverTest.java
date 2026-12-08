package com.ecopulse.plantation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeasonResolverTest {

    @ParameterizedTest(name = "month {0} -> {1}, planting now: {2}")
    @CsvSource({
            "1,  SPRING,  false", "2,  SPRING,  true",  "3,  SPRING,  true",  "4,  SPRING,  true",
            "5,  MONSOON, false", "6,  MONSOON, false", "7,  MONSOON, true",  "8,  MONSOON, true",
            "9,  MONSOON, true",  "10, SPRING,  false", "11, SPRING,  false", "12, SPRING,  false"})
    void everyMonth(int month, Season season, boolean now) {
        assertEquals(new SeasonResolver.PlantingSeason(season, now),
                SeasonResolver.resolve(LocalDate.of(2026, month, 15)));
    }

    @ParameterizedTest(name = "{0} -> {1}, {2}")
    @CsvSource({
            "2027-01-31, SPRING,  false", "2027-02-01, SPRING,  true",
            "2027-04-30, SPRING,  true",  "2027-05-01, MONSOON, false",
            "2027-06-30, MONSOON, false", "2027-07-01, MONSOON, true",
            "2027-09-30, MONSOON, true",  "2027-10-01, SPRING,  false",
            "2026-12-31, SPRING,  false", "2027-01-01, SPRING,  false",
            "2028-02-29, SPRING,  true"})
    void boundaries(LocalDate date, Season season, boolean now) {
        assertEquals(new SeasonResolver.PlantingSeason(season, now), SeasonResolver.resolve(date));
    }

    @ParameterizedTest(name = "{0} on {1} -> {2}")
    @CsvSource({
            "SPRING,  2027-03-10, true", "SPRING,  2027-08-10, false",
            "MONSOON, 2027-08-10, true", "MONSOON, 2027-03-10, false"})
    void aRequestedSeasonIsCurrentOnlyInsideItsMonths(Season season, LocalDate date, boolean expected) {
        assertEquals(expected, SeasonResolver.isPlantingTime(season, date));
    }
}
