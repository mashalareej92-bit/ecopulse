package com.ecopulse.rainwater;

/** Where the rainfall figure came from (docs/api-contract.md, Rainwater calculator). */
public enum RainfallSource {
    /** Fetched from Open-Meteo for this request. */
    FORECAST,
    /** A saved forecast: still fresh, or older and returned because Open-Meteo failed. */
    CACHED,
    /** Typed in by the user; Open-Meteo was not called. */
    MANUAL
}
