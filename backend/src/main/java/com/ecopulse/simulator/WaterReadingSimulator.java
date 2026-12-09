package com.ecopulse.simulator;

import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.station.Station;
import com.ecopulse.water.WaterLevel;
import com.ecopulse.water.WaterQualityClassifier;
import com.ecopulse.water.WaterReading;
import com.ecopulse.water.WaterReadingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulated pH / TDS / turbidity (docs/thresholds.md section 3): a slow, smooth random walk per station and
 * parameter, a small daily pattern, and a rare excursion event so each kind of water alert can be demonstrated.
 *
 * An event hits ONE parameter of ONE station and rises and falls smoothly over 30 to 60 minutes (a half sine),
 * so the chart shows a bump, not a jump. They start on average every 10 hours per station. Most (88%) peak at
 * CAUTION level; about 1 in 8 peaks just past it, at NEEDS_FURTHER_TESTING.
 * (Before: every reading had a 1 in 20 chance of a one-reading spike straight to the limits, about one every 40
 * minutes per station, a third of them in pH, from normal to 5.8-6.4 or 8.6-9.2 and back.)
 */
@Component
public class WaterReadingSimulator implements ReadingSimulator {

    private static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");

    /** Mean time between events at one station. */
    private static final double MEAN_HOURS_BETWEEN_EVENTS = 10;
    /** Events only start while readings are close together; hourly history backfill is left calm. */
    private static final Duration MAX_STEP_FOR_EVENT = Duration.ofMinutes(10);
    private static final long EVENT_MIN_MINUTES = 30, EVENT_MAX_MINUTES = 60;
    private static final double SEVERE_SHARE = 0.12;

    // Walk: noise per reading and the pull back to the middle. Smaller than before (0.12 and 0.97), so it drifts.
    private static final double WALK_NOISE = 0.035;
    private static final double WALK_PULL = 0.985;
    // Sensor noise on top of the walk.
    private static final double PH_NOISE = 0.01, TDS_NOISE = 1.5, TURBIDITY_NOISE = 0.02;

    // Typical ranges.
    private static final double PH_MIN = 6.8, PH_MAX = 8.2;
    private static final double TDS_MIN = 150, TDS_MAX = 450;
    private static final double TURBIDITY_MIN = 0.5, TURBIDITY_MAX = 4;

    // Event peaks. CAUTION: past the normal limit, inside the caution band (pH 6.0-6.5 / 8.5-9.0, TDS 500-1000,
    // turbidity 5-10). SEVERE: just past the caution limit. All inside the spike limits of thresholds.md.
    private static final double PH_CAUTION_LOW_MIN = 6.2, PH_CAUTION_LOW_MAX = 6.45;
    private static final double PH_CAUTION_HIGH_MIN = 8.55, PH_CAUTION_HIGH_MAX = 8.8;
    private static final double PH_SEVERE_LOW_MIN = 5.9, PH_SEVERE_LOW_MAX = 5.98;
    private static final double PH_SEVERE_HIGH_MIN = 9.05, PH_SEVERE_HIGH_MAX = 9.15;
    private static final double TDS_CAUTION_MIN = 520, TDS_CAUTION_MAX = 700;
    private static final double TDS_SEVERE_MIN = 1020, TDS_SEVERE_MAX = 1150;
    private static final double TURBIDITY_CAUTION_MIN = 5.3, TURBIDITY_CAUTION_MAX = 7;
    private static final double TURBIDITY_SEVERE_MIN = 10.3, TURBIDITY_SEVERE_MAX = 11.5;

    private enum Parameter { PH, TDS, TURBIDITY }

    /** One running excursion: which parameter, where it peaks, and when it starts and ends. */
    private record Event(Parameter parameter, double peak, Instant start, Instant end) {
        /** 0 at the start, 1 in the middle, 0 at the end. */
        double envelope(Instant at) {
            double done = (double) Duration.between(start, at).toMillis() / Duration.between(start, end).toMillis();
            return Math.sin(Math.PI * clamp(done, 0, 1));
        }
    }

    /** Random-walk position per station, each in [-1, 1] across that parameter's typical range. */
    private static final class Walk {
        double ph;
        double tds;
        double turbidity;
        Instant lastAt;
        Event event;
    }

    private final WaterReadingRepository repository;
    private final WaterQualityClassifier classifier;
    private final Map<Long, Walk> walks = new ConcurrentHashMap<>();
    private final Random random;

    @Autowired
    public WaterReadingSimulator(WaterReadingRepository repository, WaterQualityClassifier classifier) {
        this(repository, classifier, new Random());
    }

    /** For tests: a seeded Random makes a run repeatable. */
    WaterReadingSimulator(WaterReadingRepository repository, WaterQualityClassifier classifier, Random random) {
        this.repository = repository;
        this.classifier = classifier;
        this.random = random;
    }

    @Override
    public String name() {
        return "water";
    }

    @Override
    public boolean hasReadings(Station station) {
        return repository.existsByStationId(station.getId());
    }

    @Override
    public synchronized void record(Station station, Instant at) {
        Walk walk = walks.computeIfAbsent(station.getId(), id -> newWalk());
        walk.ph = step(walk.ph);
        walk.tds = step(walk.tds);
        walk.turbidity = step(walk.turbidity);

        double hour = hourInPakistan(at);
        // Small daily pattern: TDS a little higher in the afternoon (low flow), turbidity in the morning (pumping).
        double tdsDaily = 1 + 0.05 * Math.cos(2 * Math.PI * (hour - 15) / 24);
        double turbidityDaily = 1 + 0.10 * Math.cos(2 * Math.PI * (hour - 8) / 24);

        double ph = clamp(onRange(walk.ph, PH_MIN, PH_MAX) + random.nextGaussian() * PH_NOISE, PH_MIN, PH_MAX);
        double tds = clamp(onRange(walk.tds, TDS_MIN, TDS_MAX) * tdsDaily + random.nextGaussian() * TDS_NOISE,
                TDS_MIN, TDS_MAX);
        double turbidity = clamp(onRange(walk.turbidity, TURBIDITY_MIN, TURBIDITY_MAX) * turbidityDaily
                + random.nextGaussian() * TURBIDITY_NOISE, TURBIDITY_MIN, TURBIDITY_MAX);

        // Excursion: the normal value is pulled towards the event's peak and back, smoothly. The walk itself is
        // not moved, so when the event ends the reading is simply back on its normal drift.
        Event event = currentEvent(walk, at);
        if (event != null) {
            double e = event.envelope(at);
            switch (event.parameter()) {
                case PH -> ph += e * (event.peak() - ph);
                case TDS -> tds += e * (event.peak() - tds);
                case TURBIDITY -> turbidity += e * (event.peak() - turbidity);
            }
        }

        // Same scales as the V1 columns: pH DECIMAL(4,2), TDS DECIMAL(7,1), turbidity DECIMAL(6,2).
        BigDecimal phValue = round(ph, 2);
        BigDecimal tdsValue = round(tds, 1);
        BigDecimal turbidityValue = round(turbidity, 2);
        WaterLevel status = classifier.classify(phValue, tdsValue, turbidityValue);
        repository.save(new WaterReading(station, phValue, tdsValue, turbidityValue, status,
                EnvironmentalReading.SOURCE_SIMULATED, at));
    }

    private Walk newWalk() {
        Walk w = new Walk();
        w.ph = uniform(-0.5, 0.5);
        w.tds = uniform(-0.5, 0.5);
        w.turbidity = uniform(-0.5, 0.5);
        return w;
    }

    /** Slow random walk, pulled gently back towards the middle of the range. */
    private double step(double level) {
        return clamp(level * WALK_PULL + random.nextGaussian() * WALK_NOISE, -1, 1);
    }

    /** The event running at this time: the current one, or a new one with a small chance, or null. */
    private Event currentEvent(Walk walk, Instant at) {
        Instant last = walk.lastAt;
        walk.lastAt = at;
        if (walk.event != null && at.isBefore(walk.event.end())) {
            return walk.event;
        }
        walk.event = null;
        if (last == null || !at.isAfter(last) || Duration.between(last, at).compareTo(MAX_STEP_FOR_EVENT) > 0) {
            return null;
        }
        // Chance that an event starts during this step: the exponential rate for the time since the last reading.
        double hours = Duration.between(last, at).toMillis() / 3_600_000.0;
        if (random.nextDouble() >= 1 - Math.exp(-hours / MEAN_HOURS_BETWEEN_EVENTS)) {
            return null;
        }
        boolean severe = random.nextDouble() < SEVERE_SHARE;
        Parameter parameter = switch (random.nextInt(10)) {
            case 0, 1, 2, 3 -> Parameter.PH;
            case 4, 5, 6 -> Parameter.TDS;
            default -> Parameter.TURBIDITY;
        };
        double peak = switch (parameter) {
            case PH -> random.nextBoolean()
                    ? (severe ? uniform(PH_SEVERE_LOW_MIN, PH_SEVERE_LOW_MAX) : uniform(PH_CAUTION_LOW_MIN, PH_CAUTION_LOW_MAX))
                    : (severe ? uniform(PH_SEVERE_HIGH_MIN, PH_SEVERE_HIGH_MAX) : uniform(PH_CAUTION_HIGH_MIN, PH_CAUTION_HIGH_MAX));
            case TDS -> severe ? uniform(TDS_SEVERE_MIN, TDS_SEVERE_MAX) : uniform(TDS_CAUTION_MIN, TDS_CAUTION_MAX);
            case TURBIDITY -> severe ? uniform(TURBIDITY_SEVERE_MIN, TURBIDITY_SEVERE_MAX)
                    : uniform(TURBIDITY_CAUTION_MIN, TURBIDITY_CAUTION_MAX);
        };
        long minutes = EVENT_MIN_MINUTES + random.nextInt((int) (EVENT_MAX_MINUTES - EVENT_MIN_MINUTES + 1));
        walk.event = new Event(parameter, peak, at, at.plus(Duration.ofMinutes(minutes)));
        return walk.event;
    }

    /** Maps a walk position in [-1, 1] onto [min, max]. */
    private static double onRange(double level, double min, double max) {
        return min + (level + 1) / 2 * (max - min);
    }

    private static double hourInPakistan(Instant at) {
        ZonedDateTime local = at.atZone(PAKISTAN);
        return local.getHour() + local.getMinute() / 60.0;
    }

    private double uniform(double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static BigDecimal round(double v, int scale) {
        return BigDecimal.valueOf(v).setScale(scale, RoundingMode.HALF_UP);
    }
}
