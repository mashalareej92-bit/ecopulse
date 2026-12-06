package com.ecopulse.air;

import com.ecopulse.common.EnvironmentalReading;
import com.ecopulse.station.Station;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

/** One PM2.5 / PM10 measurement at a station (table air_reading, V1). */
@Entity
@Table(name = "air_reading")
public class AirReading extends EnvironmentalReading {

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal pm25;

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal pm10;

    // V1 stores enums as VARCHAR. Without @JdbcTypeCode, Hibernate 6 on MySQL expects a native
    // ENUM column and schema validation fails.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 40)
    private AirQualityCategory category;

    protected AirReading() {
    }

    public AirReading(Station station, BigDecimal pm25, BigDecimal pm10,
                      AirQualityCategory category, String source, Instant recordedAt) {
        super(station, source, recordedAt);
        this.pm25 = pm25;
        this.pm10 = pm10;
        this.category = category;
    }

    public BigDecimal getPm25() { return pm25; }
    public BigDecimal getPm10() { return pm10; }
    public AirQualityCategory getCategory() { return category; }
}
