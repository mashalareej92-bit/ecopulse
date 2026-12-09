package com.ecopulse.plantation;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashSet;
import java.util.Set;

/** A tree or shrub (table tree_species, V1; rows from V3). */
@Entity
@Table(name = "tree_species")
public class Species {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "common_name", nullable = false, length = 80, unique = true)
    private String commonName;

    @Column(name = "urdu_name", length = 80)
    private String urduName;

    @Column(name = "scientific_name", nullable = false, length = 120, unique = true)
    private String scientificName;

    @Column(nullable = false, length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "water_need", nullable = false, length = 10)
    private WaterNeed waterNeed;

    @Column(name = "source_url", nullable = false, length = 255)
    private String sourceUrl;

    // Indicative guidance for the fit score (V6). Not agronomic advice.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @ColumnDefault("'MEDIUM'") // the same defaults as V6, for the schema the tests generate
    @Column(name = "pollution_tolerance", nullable = false, length = 10)
    private PollutionTolerance pollutionTolerance = PollutionTolerance.MEDIUM;

    /** Empty means unknown. */
    @Convert(converter = CsvEnumSets.SoilSet.class)
    @ColumnDefault("''")
    @Column(name = "soil_suitability", nullable = false, length = 40)
    private Set<Soil> soilSuitability = new HashSet<>();

    @Convert(converter = CsvEnumSets.ContextSet.class)
    @ColumnDefault("''")
    @Column(name = "planting_context", nullable = false, length = 80)
    private Set<PlantingContext> plantingContext = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "species_suitability", joinColumns = @JoinColumn(name = "species_id"))
    private Set<Suitability> suitability = new HashSet<>();

    protected Species() {
    }

    public Species(String commonName, String urduName, String scientificName, String description,
                   WaterNeed waterNeed, String sourceUrl, Set<Suitability> suitability) {
        this.commonName = commonName;
        this.urduName = urduName;
        this.scientificName = scientificName;
        this.description = description;
        this.waterNeed = waterNeed;
        this.sourceUrl = sourceUrl;
        this.suitability = new HashSet<>(suitability);
    }

    public Species(String commonName, String urduName, String scientificName, String description,
                   WaterNeed waterNeed, String sourceUrl, Set<Suitability> suitability,
                   PollutionTolerance pollutionTolerance, Set<Soil> soilSuitability,
                   Set<PlantingContext> plantingContext) {
        this(commonName, urduName, scientificName, description, waterNeed, sourceUrl, suitability);
        this.pollutionTolerance = pollutionTolerance;
        this.soilSuitability = new HashSet<>(soilSuitability);
        this.plantingContext = new HashSet<>(plantingContext);
    }

    public Long getId() { return id; }
    public String getCommonName() { return commonName; }
    public String getUrduName() { return urduName; }
    public String getScientificName() { return scientificName; }
    public String getDescription() { return description; }
    public WaterNeed getWaterNeed() { return waterNeed; }
    public PollutionTolerance getPollutionTolerance() { return pollutionTolerance; }
    public Set<Soil> getSoilSuitability() { return soilSuitability; }
    public Set<PlantingContext> getPlantingContext() { return plantingContext; }
}
