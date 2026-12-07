package com.ecopulse.rainwater;

import java.util.List;

/** What a WeatherClient returns: daily rainfall totals, first day first. */
public record ForecastResult(List<DailyRainfall> days) {
}
