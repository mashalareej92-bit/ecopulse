package com.ecopulse.app.network.dto;

/** One day of R1's dailyRainfall: date as "2026-12-10" and the forecast rainfall in mm. */
public class DailyRainfallDto {

    private String date;
    private double mm;

    public String getDate() { return date; }
    public double getMm() { return mm; }
}
