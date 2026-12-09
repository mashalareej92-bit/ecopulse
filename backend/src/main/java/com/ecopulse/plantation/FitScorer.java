package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Scores how well a species fits, and why. Plain Java: every rule is a fixed number, so it can be unit-tested and
 * explained. The species list P2 scores has already been filtered by region and season, which is the base of the
 * score. All attributes are indicative guidance, not agronomic advice.
 *
 * <pre>
 * start 60
 *   season: planting season now +10, not yet -10
 *   air (only with a home station reading), polluted air: tolerance HIGH +15, LOW -35, MEDIUM 0
 *   soil (only if the user chose one and the species lists soils): suits +15, does not -20
 *   rain (only with a forecast): DRY week: water need HIGH -25, LOW +5; WET week: MEDIUM or HIGH +5
 * verdict: 65 or more GOOD_FIT, 40 or more POSSIBLE, below that NOT_RECOMMENDED_NOW
 *   out of season nothing is better than POSSIBLE (it is not the time to plant yet)
 * </pre>
 */
public final class FitScorer {

    static final int BASE = 60;
    static final int GOOD_FIT_MIN = 65;
    static final int POSSIBLE_MIN = 40;
    static final int MAX_REASONS = 3;

    /** Air at the home station, from its latest reading. UNHEALTHY_SENSITIVE and worse count as polluted. */
    public enum Air {
        CLEAN, POLLUTED;

        public static Air of(AirQualityCategory category) {
            if (category == null) {
                return null;
            }
            return category.ordinal() >= AirQualityCategory.UNHEALTHY_SENSITIVE.ordinal() ? POLLUTED : CLEAN;
        }
    }

    /** What is known about the area and the user's choice. A null part is not known and has no effect. */
    public record Conditions(boolean plantingSeasonNow, Air air, Soil soil, RainOutlook.Level rain) {
    }

    public record Result(int score, FitVerdict verdict, List<FitReason> reasons) {
    }

    private record Effect(FitReason reason, int delta) {
    }

    private FitScorer() {
    }

    public static Result score(WaterNeed waterNeed, PollutionTolerance tolerance, Set<Soil> soils, Conditions c) {
        List<Effect> effects = new ArrayList<>();
        Effect season = new Effect(c.plantingSeasonNow() ? FitReason.SEASON_NOW : FitReason.PLAN_AHEAD,
                c.plantingSeasonNow() ? 10 : -10);
        effects.add(season);

        if (c.air() == Air.POLLUTED && tolerance != null) {
            switch (tolerance) {
                case HIGH -> effects.add(new Effect(FitReason.TOLERATES_POLLUTION, 15));
                case LOW -> effects.add(new Effect(FitReason.SENSITIVE_TO_POLLUTION, -35));
                case MEDIUM -> { }
            }
        }
        if (c.soil() != null && soils != null && !soils.isEmpty()) {
            effects.add(soils.contains(c.soil())
                    ? new Effect(FitReason.SUITS_SOIL, 15)
                    : new Effect(FitReason.POOR_SOIL_MATCH, -20));
        }
        if (c.rain() == RainOutlook.Level.DRY && waterNeed == WaterNeed.HIGH) {
            effects.add(new Effect(FitReason.NEEDS_WATER_DRY_WEEK, -25));
        } else if (c.rain() == RainOutlook.Level.DRY && waterNeed == WaterNeed.LOW) {
            effects.add(new Effect(FitReason.DROUGHT_HARDY, 5));
        } else if (c.rain() == RainOutlook.Level.WET && (waterNeed == WaterNeed.MEDIUM || waterNeed == WaterNeed.HIGH)) {
            effects.add(new Effect(FitReason.RAIN_EXPECTED, 5));
        }

        int score = BASE + effects.stream().mapToInt(Effect::delta).sum();
        return new Result(score, verdict(score, c.plantingSeasonNow()), reasons(effects, season));
    }

    static FitVerdict verdict(int score, boolean plantingSeasonNow) {
        if (score >= GOOD_FIT_MIN && plantingSeasonNow) {
            return FitVerdict.GOOD_FIT;
        }
        return score >= POSSIBLE_MIN ? FitVerdict.POSSIBLE : FitVerdict.NOT_RECOMMENDED_NOW;
    }

    /** The season reason always, plus the two biggest other effects; shown biggest first. */
    private static List<FitReason> reasons(List<Effect> effects, Effect season) {
        List<Effect> others = new ArrayList<>(effects);
        others.remove(season);
        others.sort(Comparator.comparingInt((Effect e) -> Math.abs(e.delta())).reversed());
        List<Effect> chosen = new ArrayList<>();
        chosen.add(season);
        chosen.addAll(others.subList(0, Math.min(MAX_REASONS - 1, others.size())));
        chosen.sort(Comparator.comparingInt((Effect e) -> Math.abs(e.delta())).reversed());
        return chosen.stream().map(Effect::reason).toList();
    }
}
