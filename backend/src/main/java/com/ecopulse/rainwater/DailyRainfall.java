package com.ecopulse.rainwater;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One forecast day: {date, mm}. Used by WeatherClient and in the R1 response's dailyRainfall. */
public record DailyRainfall(LocalDate date, BigDecimal mm) {
}
