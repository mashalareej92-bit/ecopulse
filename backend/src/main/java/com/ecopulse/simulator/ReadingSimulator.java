package com.ecopulse.simulator;

import com.ecopulse.station.Station;

import java.time.Instant;

/**
 * One kind of simulated sensor. SensorSimulator calls every bean that implements this interface.
 *
 * EXTENSION POINT: to simulate water, add a @Component WaterReadingSimulator implements ReadingSimulator
 * (ranges in docs/thresholds.md section 3). SensorSimulator needs no change.
 */
public interface ReadingSimulator {

    /** Short name for logs, e.g. "air". */
    String name();

    /** True if the station already has at least one reading of this kind (then no backfill is needed). */
    boolean hasReadings(Station station);

    /** Generates and saves one SIMULATED reading for the station, timestamped {@code at}. */
    void record(Station station, Instant at);
}
