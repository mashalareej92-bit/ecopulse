package com.ecopulse.air;

import com.ecopulse.station.Station;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Live values where there are any, the backup for the rest: for every station when the live source fails,
 * or only for the stations it had no values for. Each such run logs a WARN.
 */
public class FallbackAirDataSource implements AirDataSource {

    private static final Logger log = LoggerFactory.getLogger(FallbackAirDataSource.class);

    private final AirDataSource primary;
    private final AirDataSource backup;

    public FallbackAirDataSource(AirDataSource primary, AirDataSource backup) {
        this.primary = primary;
        this.backup = backup;
    }

    @Override
    public List<AirSample> fetch(List<Station> stations) {
        Map<Long, AirSample> byStation = new HashMap<>();
        boolean failed = false;
        try {
            primary.fetch(stations).forEach(s -> byStation.put(s.station().getId(), s));
        } catch (RuntimeException e) {
            failed = true;
            log.warn("Live air data unavailable, using simulated values: {}", e.toString());
        }
        List<Station> missing = stations.stream().filter(s -> !byStation.containsKey(s.getId())).toList();
        if (!missing.isEmpty()) {
            if (!failed) {
                log.warn("No live air values for {}, using simulated values",
                        missing.stream().map(Station::getName).toList());
            }
            backup.fetch(missing).forEach(s -> byStation.put(s.station().getId(), s));
        }
        List<AirSample> result = new ArrayList<>();
        stations.forEach(s -> {
            AirSample sample = byStation.get(s.getId());
            if (sample != null) {
                result.add(sample);
            }
        });
        return result;
    }
}
