package com.ecopulse.rainwater;

import com.ecopulse.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

/** One saved R1 calculation (table rainwater_calculation, V1). Rows are never changed after insert. */
@Entity
@Table(name = "rainwater_calculation")
public class RainwaterCalculation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "roof_area_m2", nullable = false, precision = 8, scale = 2)
    private BigDecimal roofAreaM2;

    // V1 stores enums as VARCHAR; see WaterReading for why @JdbcTypeCode is needed.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "roof_type", nullable = false, length = 20)
    private RoofType roofType;

    @Column(name = "runoff_factor", nullable = false, precision = 3, scale = 2)
    private BigDecimal runoffFactor;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    // TINYINT in V1; 0 for MANUAL, where no forecast was used.
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "forecast_days", nullable = false)
    private int forecastDays;

    @Column(name = "rainfall_mm", nullable = false, precision = 7, scale = 2)
    private BigDecimal rainfallMm;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "rainfall_source", nullable = false, length = 10)
    private RainfallSource rainfallSource;

    @Column(name = "harvested_litres", nullable = false, precision = 12, scale = 1)
    private BigDecimal harvestedLitres;

    @Column(name = "suggested_tank_litres", nullable = false)
    private int suggestedTankLitres;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RainwaterCalculation() {
    }

    public RainwaterCalculation(User user, BigDecimal roofAreaM2, RoofType roofType,
                                BigDecimal latitude, BigDecimal longitude, int forecastDays,
                                BigDecimal rainfallMm, RainfallSource rainfallSource,
                                BigDecimal harvestedLitres, int suggestedTankLitres) {
        this.user = user;
        this.roofAreaM2 = roofAreaM2;
        this.roofType = roofType;
        this.runoffFactor = roofType.runoffFactor();
        this.latitude = latitude;
        this.longitude = longitude;
        this.forecastDays = forecastDays;
        this.rainfallMm = rainfallMm;
        this.rainfallSource = rainfallSource;
        this.harvestedLitres = harvestedLitres;
        this.suggestedTankLitres = suggestedTankLitres;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public BigDecimal getRoofAreaM2() { return roofAreaM2; }
    public RoofType getRoofType() { return roofType; }
    public BigDecimal getRunoffFactor() { return runoffFactor; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public int getForecastDays() { return forecastDays; }
    public BigDecimal getRainfallMm() { return rainfallMm; }
    public RainfallSource getRainfallSource() { return rainfallSource; }
    public BigDecimal getHarvestedLitres() { return harvestedLitres; }
    public int getSuggestedTankLitres() { return suggestedTankLitres; }
    public Instant getCreatedAt() { return createdAt; }
}
