package com.ecopulse.alerts;

import com.ecopulse.air.AirReading;
import com.ecopulse.user.User;
import com.ecopulse.water.WaterReading;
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

import java.time.Instant;

/** An alert for one user (table alert, V1). It points at exactly one reading of its own type. */
@Entity
@Table(name = "alert")
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "alert_type", nullable = false, length = 10)
    private AlertType alertType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private AlertSeverity severity;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "air_reading_id")
    private AirReading airReading;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "water_reading_id")
    private WaterReading waterReading;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    /** The time of the reading that raised the alert; the 30-minute de-duplication is measured from it. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Alert() {
    }

    private Alert(User user, AlertType alertType, AlertSeverity severity, String title, String message,
                  AirReading airReading, WaterReading waterReading, Instant createdAt) {
        this.user = user;
        this.alertType = alertType;
        this.severity = severity;
        this.title = title;
        this.message = message;
        this.airReading = airReading;
        this.waterReading = waterReading;
        this.createdAt = createdAt;
    }

    public static Alert air(User user, AlertSeverity severity, String title, String message, AirReading reading) {
        return new Alert(user, AlertType.AIR, severity, title, message, reading, null, reading.getRecordedAt());
    }

    public static Alert water(User user, AlertSeverity severity, String title, String message, WaterReading reading) {
        return new Alert(user, AlertType.WATER, severity, title, message, null, reading, reading.getRecordedAt());
    }

    /** L3: already read stays read. */
    public void markRead() {
        this.read = true;
    }

    public Long getId() { return id; }
    public AlertType getAlertType() { return alertType; }
    public AlertSeverity getSeverity() { return severity; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }
}
