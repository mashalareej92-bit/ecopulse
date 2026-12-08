package com.ecopulse.app.network.dto;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** W1 response and each item of W2 (docs/api-contract.md, Water quality). */
public class WaterReadingDto {

    /** One flags[] entry: how one parameter was classified. */
    public static class Flag {
        /** PH, TDS or TURBIDITY. */
        private String parameter;
        private double value;
        /** NORMAL, CAUTION or NEEDS_FURTHER_TESTING. */
        private String level;
        private String note;

        public String getParameter() { return parameter; }
        public double getValue() { return value; }
        public String getLevel() { return level; }
        public String getNote() { return note; }
    }

    private long id;
    @Nullable private StationDto station;
    private double ph;
    private double tdsMgL;
    private double turbidityNtu;
    /** Worst level of the three flags: NORMAL, CAUTION or NEEDS_FURTHER_TESTING. */
    private String status;
    @Nullable private List<Flag> flags;
    /** Always present; the app must always show it. */
    private String disclaimer;
    /** Always "SIMULATED" in v1. */
    private String source;
    /** ISO-8601 UTC. Convert to PKT for display. */
    private String recordedAt;

    public long getId() { return id; }
    @Nullable public StationDto getStation() { return station; }
    public double getPh() { return ph; }
    public double getTdsMgL() { return tdsMgL; }
    public double getTurbidityNtu() { return turbidityNtu; }
    public String getStatus() { return status; }
    @NonNull public List<Flag> getFlags() { return flags == null ? Collections.emptyList() : flags; }
    public String getDisclaimer() { return disclaimer; }
    public String getSource() { return source; }
    public String getRecordedAt() { return recordedAt; }
}
