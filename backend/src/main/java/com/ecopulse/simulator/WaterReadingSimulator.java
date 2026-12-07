package com.ecopulse.simulator;

import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.station.Station;
import com.ecopulse.water.WaterLevel;
import com.ecopulse.water.WaterQualityClassifier;
import com.ecopulse.water.WaterReading;
import com.ecopulse.water.WaterReadingRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simulated pH / TDS / turbidity (docs/thresholds.md section 3): a slow random walk per station and parameter,
 * a small daily pattern, and in about 1 reading in 20 a spike in ONE parameter, so each kind of water alert
 * can be demonstrated.
 */
@Component
public class WaterReadingSimulator implements ReadingSimulator {

    private static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");
    private static final double SPIKE_CHANCE = 1.0 / 20;

    // Typical ranges.
    private static final double PH_MIN = 6.8, PH_MAX = 8.2;
    private static final double TDS_MIN = 150, TDS_MAX = 450;
    private static final double TURBIDITY_MIN = 0.5, TURBIDITY_MAX = 4;

    // Spike ranges: always outside NORMAL, never outside the spike limits in thresholds.md.
    private static final double PH_SPIKE_LOW_MIN = 5.8, PH_SPIKE_LOW_MAX = 6.4;
    private static final double PH_SPIKE_HIGH_MIN = 8.6, PH_SPIKE_HIGH_MAX = 9.2;
    private static final double TDS_SPIKE_MIN = 550, TDS_SPIKE_MAX = 1200;
    private static final double TURBIDITY_SPIKE_MIN = 5.5, TURBIDITY_SPIKE_MAX = 12;

    /** Random-walk position per station, each in [-1, 1] across that parameter's typical range. */
    private static final class Walk {
        double ph;
        double tds;
        double turbidity;
    }

    private final WaterReadingRepository repository;
    private final WaterQualityClassifier classifier;
    private final Map<Long, Walk> walks = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public WaterReadingSimulator(WaterReadingRepository repository, WaterQualityClassifier classifier) {
        this.repository = repository;
        this.classifier = classifier;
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

        double ph = onRange(walk.ph, PH_MIN, PH_MAX);
        double tds = clamp(onRange(walk.tds, TDS_MIN, TDS_MAX) * tdsDaily, TDS_MIN, TDS_MAX);
        double turbidity = clamp(onRange(walk.turbidity, TURBIDITY_MIN, TURBIDITY_MAX) * turbidityDaily,
                TURBIDITY_MIN, TURBIDITY_MAX);

        // Spike: a one-off reading; the walk is not moved, so the next reading is normal again.
        if (random.nextDouble() < SPIKE_CHANCE) {
            switch (random.nextInt(3)) {
                case 0 -> ph = random.nextBoolean()
                        ? uniform(PH_SPIKE_LOW_MIN, PH_SPIKE_LOW_MAX)
                        : uniform(PH_SPIKE_HIGH_MIN, PH_SPIKE_HIGH_MAX);
                case 1 -> tds = uniform(TDS_SPIKE_MIN, TDS_SPIKE_MAX);
                default -> turbidity = uniform(TURBIDITY_SPIKE_MIN, TURBIDITY_SPIKE_MAX);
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
        return clamp(level * 0.97 + random.nextGaussian() * 0.12, -1, 1);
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
