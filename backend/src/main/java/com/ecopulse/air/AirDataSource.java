package com.ecopulse.air;

import com.ecopulse.station.Station;

import java.util.List;

/** Where air values come from: OpenMeteoAirSource (live), SimulatedAirSource, or both (FallbackAirDataSource). */
public interface AirDataSource {

    /**
     * Current values for the stations, at most one per station. A station without usable values is left out.
     * Any RuntimeException means the source is unavailable.
     */
    List<AirSample> fetch(List<Station> stations);
}
