package com.ecopulse.water;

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

/** One pH / TDS / turbidity measurement at a station (table water_reading, V1). */
@Entity
@Table(name = "water_reading")
public class WaterReading extends EnvironmentalReading {

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal ph;

    @Column(name = "tds_mg_l", nullable = false, precision = 7, scale = 1)
    private BigDecimal tdsMgL;

    @Column(name = "turbidity_ntu", nullable = false, precision = 6, scale = 2)
    private BigDecimal turbidityNtu;

    // V1 stores enums as VARCHAR. Without @JdbcTypeCode, Hibernate 6 on MySQL expects a native
    // ENUM column and schema validation fails.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private WaterLevel status;

    protected WaterReading() {
    }

    public WaterReading(Station station, BigDecimal ph, BigDecimal tdsMgL, BigDecimal turbidityNtu,
                        WaterLevel status, String source, Instant recordedAt) {
        super(station, source, recordedAt);
        this.ph = ph;
        this.tdsMgL = tdsMgL;
        this.turbidityNtu = turbidityNtu;
        this.status = status;
    }

    public BigDecimal getPh() { return ph; }
    public BigDecimal getTdsMgL() { return tdsMgL; }
    public BigDecimal getTurbidityNtu() { return turbidityNtu; }
    public WaterLevel getStatus() { return status; }
}
