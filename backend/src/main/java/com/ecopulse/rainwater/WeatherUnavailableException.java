package com.ecopulse.rainwater;

/** Open-Meteo failed and no forecast is cached for that place. GlobalExceptionHandler maps it to 503. */
public class WeatherUnavailableException extends RuntimeException {

    public WeatherUnavailableException(Throwable cause) {
        super("Weather forecast is unavailable right now. Please try again later, "
                + "or enter the expected rainfall manually.", cause);
    }
}
