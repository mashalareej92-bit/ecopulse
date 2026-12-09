package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.common.NotFoundException;
import com.ecopulse.common.ValidationFailedException;
import com.ecopulse.rainwater.ForecastCache;
import com.ecopulse.rainwater.RainwaterCalculator;
import com.ecopulse.station.Station;
import com.ecopulse.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** P1 to P3. "Today" is the date in Pakistan. */
@Service
public class PlantationService {

    static final ZoneId PAKISTAN = ZoneId.of("Asia/Karachi");
    static final LocalDate EARLIEST_PLANTING = LocalDate.of(2000, 1, 1);
    /** Always the end of P2's advice. */
    static final String DISCLAIMER = "General guidance only, not agronomic advice: "
            + "check with a local nursery or forest department before planting.";

    private static final Logger log = LoggerFactory.getLogger(PlantationService.class);
    private static final Duration AIR_MAX_AGE = Duration.ofHours(6);

    private final SpeciesRepository speciesRepository;
    private final PlantationLogRepository logRepository;
    private final ForecastCache forecastCache;
    private final AirReadingRepository airReadingRepository;
    private final RainwaterCalculator calculator = new RainwaterCalculator();

    public PlantationService(SpeciesRepository speciesRepository, PlantationLogRepository logRepository,
                             ForecastCache forecastCache, AirReadingRepository airReadingRepository) {
        this.speciesRepository = speciesRepository;
        this.logRepository = logRepository;
        this.forecastCache = forecastCache;
        this.airReadingRepository = airReadingRepository;
    }

    /** P1: every region, in the contract's order. */
    public List<RegionDto> getRegions() {
        return Arrays.stream(Region.values()).map(r -> new RegionDto(r, r.label())).toList();
    }

    /** P2 without a user: no home station, no soil. */
    public RecommendationsDto getRecommendations(Region region, Season requested) {
        return getRecommendations(null, region, requested, null);
    }

    /**
     * P2: species for the region in the given season (default: the current or next one), ranked by how well they
     * fit the home station's air, the rain outlook and the soil the user chose. Whatever is not known is left out
     * of the scoring and the response says so; air or weather trouble never fails the request.
     */
    public RecommendationsDto getRecommendations(User user, Region region, Season requested, Soil soil) {
        LocalDate today = LocalDate.now(PAKISTAN);
        Season season = requested != null ? requested : SeasonResolver.resolve(today).season();
        boolean now = SeasonResolver.isPlantingTime(season, today);
        List<Species> found = speciesRepository.findSuitable(region, season);

        Station station = user == null ? null : user.getHomeStation();
        RainOutlook rain = rainOutlook(user);
        AirQualityCategory airCategory = airCategory(station);
        FitScorer.Conditions conditions = new FitScorer.Conditions(now, FitScorer.Air.of(airCategory), soil,
                rain == null ? null : rain.level());

        record Scored(Species species, FitScorer.Result fit) {
        }
        List<SpeciesDto> species = found.stream()
                .map(s -> new Scored(s, FitScorer.score(s.getWaterNeed(), s.getPollutionTolerance(),
                        s.getSoilSuitability(), conditions)))
                .sorted(Comparator.comparingInt((Scored s) -> s.fit().score()).reversed()
                        .thenComparing(s -> s.species().getCommonName()))
                .map(s -> SpeciesDto.from(s.species(), s.fit()))
                .toList();
        Feasibility feasibility = Feasibility.of(season, now, station != null, airCategory,
                rain == null ? null : rain.level(), soil);
        return new RecommendationsDto(region, season, now, advice(season, now, species.isEmpty()), species, rain,
                feasibility);
    }

    /**
     * The home station's latest air category, or null if there is no station, no reading, only an old reading
     * (live data is hourly, so up to 6 hours counts as current), or any trouble reading it.
     */
    AirQualityCategory airCategory(Station station) {
        if (station == null) {
            return null;
        }
        try {
            return airReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(station.getId())
                    .filter(r -> r.getRecordedAt().isAfter(Instant.now().minus(AIR_MAX_AGE)))
                    .map(AirReading::getCategory)
                    .orElse(null);
        } catch (RuntimeException ex) {
            log.warn("No air reading for station {}: {}", station.getId(), ex.toString());
            return null;
        }
    }

    /**
     * P2's rainOutlook: the next 7 days' forecast rain at the user's home station, from the same cached
     * Open-Meteo forecast as the rainwater calculator. Null without a home station, and null (never an
     * error) when the weather is unavailable, so P2 still answers.
     */
    public RainOutlook rainOutlook(User user) {
        Station station = user == null ? null : user.getHomeStation();
        if (station == null) {
            return null;
        }
        try {
            ForecastCache.Lookup forecast = forecastCache.get(station.getLatitude().doubleValue(),
                    station.getLongitude().doubleValue(), RainOutlook.FORECAST_DAYS);
            return RainOutlook.of(calculator.totalRainfallMm(forecast.dailyRainfall()));
        } catch (RuntimeException ex) {
            log.warn("No rain outlook for station {}: {}", station.getId(), ex.toString());
            return null;
        }
    }

    static String advice(Season season, boolean now, boolean noSpecies) {
        String name = season == Season.SPRING ? "Spring" : "Monsoon";
        String months = month(SeasonResolver.first(season)) + " to " + month(SeasonResolver.last(season));
        StringBuilder advice = new StringBuilder(name).append(" planting runs from ").append(months).append(". ")
                .append(now ? "It is planting season now. " : "It is not planting season yet, so plan ahead. ");
        if (noSpecies) {
            advice.append("No species are listed for this region yet. ");
        }
        return advice.append(DISCLAIMER).toString();
    }

    private static String month(java.time.Month month) {
        return month.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }

    /** P3. */
    @Transactional
    public PlantationLogDto createLog(User user, PlantationLogRequest request) {
        LocalDate today = LocalDate.now(PAKISTAN);
        if (request.plantedOn().isAfter(today)) {
            throw invalidDate("must not be in the future");
        }
        if (request.plantedOn().isBefore(EARLIEST_PLANTING)) {
            throw invalidDate("must not be before 2000-01-01");
        }
        Species species = speciesRepository.findById(request.speciesId())
                .orElseThrow(() -> new NotFoundException("Species " + request.speciesId() + " not found"));

        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().strip();
        PlantationLog log = new PlantationLog(user, species, request.treeCount().intValueExact(),
                request.locationName().strip(), coordinate(request.latitude()), coordinate(request.longitude()),
                request.plantedOn(), notes, Instant.now());
        return PlantationLogDto.from(logRepository.save(log));
    }

    private static ValidationFailedException invalidDate(String message) {
        return new ValidationFailedException("Request has invalid fields", "plantedOn", message);
    }

    /** The column keeps 6 decimals; round here so the response matches what is stored. */
    private static BigDecimal coordinate(BigDecimal value) {
        return value == null ? null : value.setScale(6, RoundingMode.HALF_UP);
    }
}
