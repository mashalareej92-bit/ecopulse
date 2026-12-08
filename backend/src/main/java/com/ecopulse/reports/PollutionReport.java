package com.ecopulse.reports;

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

/** One community pollution report (table pollution_report, V1). The photo file lives on disk; only its name is stored. */
@Entity
@Table(name = "pollution_report")
public class PollutionReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The reporter. LAZY: repositories fetch it with @EntityGraph when a DTO needs the display name.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // V1 stores enums as VARCHAR; see WaterReading for why @JdbcTypeCode is needed.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private ReportCategory category;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    /** File name inside the photo folder (e.g. "1b4e...c2.png"), or null when no photo was sent. */
    @Column(name = "photo_path", length = 255)
    private String photoPath;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PollutionReport() {
    }

    public PollutionReport(User user, ReportCategory category, String description,
                           BigDecimal latitude, BigDecimal longitude, String photoPath, Instant createdAt) {
        this.user = user;
        this.category = category;
        this.description = description;
        this.latitude = latitude;
        this.longitude = longitude;
        this.photoPath = photoPath;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public ReportCategory getCategory() { return category; }
    public String getDescription() { return description; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getPhotoPath() { return photoPath; }
    public Instant getCreatedAt() { return createdAt; }
}
