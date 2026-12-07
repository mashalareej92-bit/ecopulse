package com.ecopulse.water;

import com.ecopulse.station.StationDto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Response of W1 and each item of W2 (docs/api-contract.md, Water quality). */
public record WaterReadingDto(
        Long id,
        StationDto station,
        BigDecimal ph,
        BigDecimal tdsMgL,
        BigDecimal turbidityNtu,
        WaterLevel status,
        List<WaterFlag> flags,
        String disclaimer,
        String source,
        Instant recordedAt) {

    /** Word for word from docs/thresholds.md section 2. Always returned, and the app must always show it. */
    public static final String DISCLAIMER =
            "These values are simulated indicators, not a laboratory test. Do not use them to decide whether "
            + "water is safe to drink. If the status is Caution or Needs further testing, have the water tested "
            + "by an accredited laboratory.";

    public static WaterReadingDto from(WaterReading r, List<WaterFlag> flags) {
        return new WaterReadingDto(
                r.getId(), StationDto.from(r.getStation()),
                r.getPh(), r.getTdsMgL(), r.getTurbidityNtu(), r.getStatus(),
                flags, DISCLAIMER, r.getSource(), r.getRecordedAt());
    }
}
