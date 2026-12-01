package com.ecopulse.user;

import com.ecopulse.station.Station;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

    // Same defaults as the database table.
    private static final BigDecimal DEFAULT_PM25_THRESHOLD = new BigDecimal("55.5");
    private static final BigDecimal DEFAULT_PM10_THRESHOLD = new BigDecimal("255.0");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, length = 64, unique = true)
    private String deviceId;

    @Column(name = "display_name", length = 60)
    private String displayName;

    // EAGER: the Station table is tiny, and this avoids lazy-loading errors outside a transaction.
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "home_station_id")
    private Station homeStation;

    @Column(name = "pm25_threshold", nullable = false, precision = 6, scale = 1)
    private BigDecimal pm25Threshold;

    @Column(name = "pm10_threshold", nullable = false, precision = 6, scale = 1)
    private BigDecimal pm10Threshold;

    @Column(name = "water_alerts_enabled", nullable = false)
    private boolean waterAlertsEnabled;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected User() {
    }

    public User(String deviceId) {
        this.deviceId = deviceId;
        this.pm25Threshold = DEFAULT_PM25_THRESHOLD;
        this.pm10Threshold = DEFAULT_PM10_THRESHOLD;
        this.waterAlertsEnabled = true;
        this.createdAt = Instant.now();
    }

    /** The only way to change a profile. Callers must have validated the values already. */
    public void updateSettings(String displayName, Station homeStation,
                               BigDecimal pm25Threshold, BigDecimal pm10Threshold,
                               boolean waterAlertsEnabled) {
        this.displayName = displayName;
        this.homeStation = homeStation;
        this.pm25Threshold = pm25Threshold;
        this.pm10Threshold = pm10Threshold;
        this.waterAlertsEnabled = waterAlertsEnabled;
    }

    public Long getId() { return id; }
    public String getDeviceId() { return deviceId; }
    public String getDisplayName() { return displayName; }
    public Station getHomeStation() { return homeStation; }
    public BigDecimal getPm25Threshold() { return pm25Threshold; }
    public BigDecimal getPm10Threshold() { return pm10Threshold; }
    public boolean isWaterAlertsEnabled() { return waterAlertsEnabled; }
    public Instant getCreatedAt() { return createdAt; }
}