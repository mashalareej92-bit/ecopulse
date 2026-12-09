package com.ecopulse.rainwater;

import com.ecopulse.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
public class RainwaterService {

    private final RainwaterCalculationRepository repository;
    private final ForecastCache forecastCache;
    private final RainwaterCalculator calculator = new RainwaterCalculator();

    public RainwaterService(RainwaterCalculationRepository repository, ForecastCache forecastCache) {
        this.repository = repository;
        this.forecastCache = forecastCache;
    }

    /** R1: get rainfall (manual or forecast), calculate, save for the user, return with the saved id. */
    @Transactional
    public RainwaterResponse calculate(User user, RainwaterRequest request) {
        RoofType roofType = RoofType.valueOf(request.roofType());
        // Scales match the table columns, so what we return is exactly what was saved.
        BigDecimal roofArea = request.roofAreaM2().setScale(2, RoundingMode.HALF_UP);
        BigDecimal latitude = request.latitude().setScale(6, RoundingMode.HALF_UP);
        BigDecimal longitude = request.longitude().setScale(6, RoundingMode.HALF_UP);

        BigDecimal rainfallMm;
        List<DailyRainfall> daily;
        RainfallSource source;
        Instant fetchedAt;
        int forecastDays;

        if (request.manualRainfallMm() != null) {
            // Manual input: Open-Meteo is not called (contract R1).
            rainfallMm = request.manualRainfallMm().setScale(2, RoundingMode.HALF_UP);
            daily = List.of();
            source = RainfallSource.MANUAL;
            fetchedAt = null;
            forecastDays = 0;
        } else {
            forecastDays = request.forecastDaysOrDefault();
            ForecastCache.Lookup forecast = forecastCache.get(latitude.doubleValue(), longitude.doubleValue(),
                    forecastDays);
            daily = forecast.dailyRainfall();
            rainfallMm = calculator.totalRainfallMm(daily);
            source = forecast.source();
            fetchedAt = forecast.forecastFetchedAt();
        }

        BigDecimal harvested = calculator.harvestedLitres(rainfallMm, roofArea, roofType);
        int tank = calculator.suggestedTankLitres(harvested);

        RainwaterCalculation saved = repository.save(new RainwaterCalculation(user, roofArea, roofType,
                latitude, longitude, forecastDays, rainfallMm, source, harvested, tank));
        // The household part is answered from the request; it is not saved (no column for it).
        HouseholdSizing sizing = request.hasHousehold()
                ? calculator.sizeForHousehold(harvested, request.householdSize().intValueExact(),
                        request.storageDaysOrDefault())
                : null;
        return RainwaterResponse.from(saved, daily, fetchedAt, sizing);
    }
}
