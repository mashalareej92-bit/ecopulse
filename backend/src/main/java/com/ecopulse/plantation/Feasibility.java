package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;

import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The overall answer for the area: is now a good time to plant, in a sentence. Plain Java.
 *
 * @param level               GOOD_TIME, CAUTION (planting season, but polluted air or a dry week) or PLAN_AHEAD
 * @param summary             for example "Good time to plant: spring season, some rain expected, air quality Moderate."
 * @param homeStationUsed     false without a home station: air and rain were then not considered
 * @param airQualityUsed      the home station's latest air reading was used
 * @param rainOutlookUsed     the home station's 7-day rain forecast was used
 * @param soilUsed            the user chose a soil
 */
public record Feasibility(Level level, String summary, boolean homeStationUsed, boolean airQualityUsed,
                          boolean rainOutlookUsed, boolean soilUsed) {

    public enum Level { GOOD_TIME, CAUTION, PLAN_AHEAD }

    public static Feasibility of(Season season, boolean plantingSeasonNow, boolean hasHomeStation,
                                 AirQualityCategory air, RainOutlook.Level rain, Soil soil) {
        FitScorer.Air airLevel = FitScorer.Air.of(air);
        Level level = !plantingSeasonNow ? Level.PLAN_AHEAD
                : (airLevel == FitScorer.Air.POLLUTED || rain == RainOutlook.Level.DRY) ? Level.CAUTION
                : Level.GOOD_TIME;

        String seasonName = season == Season.SPRING ? "spring" : "monsoon";
        String head = switch (level) {
            case GOOD_TIME -> "Good time to plant: " + seasonName + " season";
            case CAUTION -> "Plant with care: " + seasonName + " season";
            case PLAN_AHEAD -> "Plan ahead: not planting season yet (" + seasonName + " planting runs "
                    + month(SeasonResolver.first(season)) + " to " + month(SeasonResolver.last(season)) + ")";
        };
        List<String> parts = new ArrayList<>();
        if (rain != null) {
            parts.add(switch (rain) {
                case WET -> "rain expected this week";
                case MODERATE -> "some rain expected this week";
                case DRY -> "a dry week ahead";
            });
        }
        if (air != null) {
            parts.add("air quality " + airLabel(air));
        }
        if (soil != null) {
            parts.add(soil.name().toLowerCase(Locale.ROOT) + " soil chosen");
        }
        StringBuilder summary = new StringBuilder(head);
        if (!parts.isEmpty()) {
            summary.append(level == Level.PLAN_AHEAD ? "; " : ", ").append(String.join(", ", parts));
        }
        summary.append('.');
        if (!hasHomeStation) {
            summary.append(" Air quality and rain were not considered because no home station is set.");
        } else if (air == null && rain == null) {
            summary.append(" No air or rain data was available just now, so only the season was considered.");
        } else if (air == null) {
            summary.append(" No recent air reading was available, so air quality was not considered.");
        } else if (rain == null) {
            summary.append(" The rain forecast was not available, so rain was not considered.");
        }
        return new Feasibility(level, summary.toString(), hasHomeStation, air != null, rain != null, soil != null);
    }

    private static String airLabel(AirQualityCategory category) {
        return switch (category) {
            case GOOD -> "Good";
            case MODERATE -> "Moderate";
            case UNHEALTHY_SENSITIVE -> "Unhealthy for sensitive groups";
            case UNHEALTHY -> "Unhealthy";
            case VERY_UNHEALTHY -> "Very unhealthy";
            case HAZARDOUS -> "Hazardous";
        };
    }

    private static String month(Month month) {
        return month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH);
    }
}
