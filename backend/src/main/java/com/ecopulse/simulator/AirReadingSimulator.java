package com.ecopulse.simulator;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirQualityClassifier;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.station.Station;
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
 * Simulated PM2.5 / PM10 (docs/thresholds.md section 3): a slow random walk per station,
 * multiplied by a daily pattern, plus a spike in about 1 reading in 20 so alerts can be demonstrated.
 */
@Component
public class AirReadingSimulator implements ReadingSimulator {

    private static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");
    private static final double SPIKE_CHANCE = 1.0 / 20;
    private static final double SPIKE_PM25_MAX = 180;
    private static final double SPIKE_PM10_MAX = 400;

    /** Typical ranges. Karachi and Lahore run higher than the other cities. */
    private record Profile(double pm25Min, double pm25Max, double pm10Min, double pm10Max) {
    }

    private static final Profile NORMAL = new Profile(15, 80, 40, 200);
    private static final Profile HIGH = new Profile(30, 110, 60, 200);

    /** Random-walk position per station: level in [-1, 1] across the PM2.5 range, PM10/PM2.5 ratio. */
    private static final class Walk {
        double level;
        double ratio;
    }

    private final AirReadingRepository repository;
    private final AirQualityClassifier classifier;
    private final Map<Long, Walk> walks = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public AirReadingSimulator(AirReadingRepository repository, AirQualityClassifier classifier) {
        this.repository = repository;
        this.classifier = classifier;
    }

    @Override
    public String name() {
        return "air";
    }

    @Override
    public boolean hasReadings(Station station) {
        return repository.existsByStationId(station.getId());
    }

    @Override
    public synchronized void record(Station station, Instant at) {
        Profile p = profileFor(station);
        Walk walk = walks.computeIfAbsent(station.getId(), id -> newWalk());

        // Slow random walk, pulled gently back towards the middle of the range.
        walk.level = clamp(walk.level * 0.97 + random.nextGaussian() * 0.12, -1, 1);
        walk.ratio = clamp(walk.ratio + random.nextGaussian() * 0.05, 1.6, 2.6);

        double mid = (p.pm25Min() + p.pm25Max()) / 2;
        double half = (p.pm25Max() - p.pm25Min()) / 2;
        double pm25 = clamp((mid + walk.level * half * 0.75) * dailyFactor(at), p.pm25Min(), p.pm25Max());
        double pm10 = Math.max(pm25, clamp(pm25 * walk.ratio, p.pm10Min(), p.pm10Max()));

        // Spike: a one-off high reading; the walk itself is not moved, so the next reading is normal again.
        if (random.nextDouble() < SPIKE_CHANCE) {
            pm25 = uniform(Math.max(pm25, 100), SPIKE_PM25_MAX);
            pm10 = uniform(Math.max(pm10, 250), SPIKE_PM10_MAX);
        }

        BigDecimal pm25Value = round1(pm25);
        BigDecimal pm10Value = round1(pm10);
        AirQualityCategory category = classifier.classify(pm25Value, pm10Value);
        repository.save(new AirReading(station, pm25Value, pm10Value, category,
                EnvironmentalReading.SOURCE_SIMULATED, at));
    }

    private Walk newWalk() {
        Walk w = new Walk();
        w.level = uniform(-0.5, 0.5);
        w.ratio = uniform(1.8, 2.2);
        return w;
    }

    private static Profile profileFor(Station station) {
        String city = station.getCity();
        return ("Karachi".equalsIgnoreCase(city) || "Lahore".equalsIgnoreCase(city)) ? HIGH : NORMAL;
    }

    /**
     * Daily pattern in Pakistan time: highest around 07:00 (night-time inversion plus morning traffic),
     * lowest around 19:00 in the evening. Range 0.8 to 1.2.
     */
    private static double dailyFactor(Instant at) {
        ZonedDateTime local = at.atZone(PAKISTAN);
        double hour = local.getHour() + local.getMinute() / 60.0;
        return 1 + 0.2 * Math.cos(2 * Math.PI * (hour - 7) / 24);
    }

    private double uniform(double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static BigDecimal round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP);
    }
}
