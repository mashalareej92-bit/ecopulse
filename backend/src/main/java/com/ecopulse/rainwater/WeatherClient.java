package com.ecopulse.rainwater;

/**
 * Source of daily rainfall forecasts. The real one is OpenMeteoClient; tests replace it
 * with a mock so they never use the internet. Any RuntimeException means "unavailable".
 */
public interface WeatherClient {

    ForecastResult fetchDailyRainfall(double lat, double lon, int days);
}
