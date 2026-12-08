package com.ecopulse.plantation;

import com.ecopulse.user.User;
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
import java.time.LocalDate;

/** A planting a user recorded (table plantation_log, V1). */
@Entity
@Table(name = "plantation_log")
public class PlantationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "species_id", nullable = false)
    private Species species;

    @Column(name = "tree_count", nullable = false)
    private int treeCount;

    @Column(name = "location_name", nullable = false, length = 120)
    private String locationName;

    @Column(precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "planted_on", nullable = false)
    private LocalDate plantedOn;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected PlantationLog() {
    }

    public PlantationLog(User user, Species species, int treeCount, String locationName, BigDecimal latitude,
                         BigDecimal longitude, LocalDate plantedOn, String notes, Instant createdAt) {
        this.user = user;
        this.species = species;
        this.treeCount = treeCount;
        this.locationName = locationName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.plantedOn = plantedOn;
        this.notes = notes;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Species getSpecies() { return species; }
    public int getTreeCount() { return treeCount; }
    public String getLocationName() { return locationName; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public LocalDate getPlantedOn() { return plantedOn; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
}
