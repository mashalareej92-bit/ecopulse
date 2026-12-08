package com.ecopulse.common;

import com.ecopulse.station.Station;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;

import java.time.Instant;

/**
 * Columns every sensor reading table shares (air_reading, water_reading): id, station_id, source, recorded_at.
 * A @MappedSuperclass has no table of its own; each subclass maps to its own table.
 */
@MappedSuperclass
public abstract class EnvironmentalReading {

    /** Made up by a simulator (docs/thresholds.md section 3). All water rows, and air rows when not live. */
    public static final String SOURCE_SIMULATED = "SIMULATED";
    /** Air only: from the Open-Meteo Air Quality API. */
    public static final String SOURCE_LIVE = "LIVE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY: repositories fetch the station explicitly (@EntityGraph) when a DTO needs it.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @Column(nullable = false, length = 20)
    private String source;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected EnvironmentalReading() {
    }

    protected EnvironmentalReading(Station station, String source, Instant recordedAt) {
        this.station = station;
        this.source = source;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public Station getStation() { return station; }
    public String getSource() { return source; }
    public Instant getRecordedAt() { return recordedAt; }
}
