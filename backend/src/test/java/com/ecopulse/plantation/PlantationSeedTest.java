package com.ecopulse.plantation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the real V3 script (Flyway is off in tests) and checks what it seeds. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional // the seeded rows are rolled back
class PlantationSeedTest {

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SpeciesRepository speciesRepository;

    @BeforeEach
    void seed() {
        ScriptUtils.executeSqlScript(DataSourceUtils.getConnection(dataSource), new EncodedResource(
                new ClassPathResource("db/migration/V3__seed_plant_species.sql"), StandardCharsets.UTF_8));
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void seedsBetween20And25Species_eachSuitableSomewhere() {
        int species = count("SELECT COUNT(*) FROM tree_species");
        assertTrue(species >= 20 && species <= 25, "species: " + species);
        assertEquals(species, count("SELECT COUNT(DISTINCT species_id) FROM species_suitability"));
    }

    @Test
    void theFourCitiesRegionsHaveSpeciesInBothSeasons_theOthersNone() {
        for (Season season : Season.values()) {
            for (Region region : Region.values()) {
                boolean seeded = region == Region.POTOHAR || region == Region.PUNJAB_PLAINS || region == Region.SINDH;
                assertEquals(seeded, !speciesRepository.findSuitable(region, season).isEmpty(),
                        region + " " + season);
            }
        }
    }

    @Test
    void urduNamesAndSourcesArriveIntact() {
        assertEquals("نیم", jdbc.queryForObject(
                "SELECT urdu_name FROM tree_species WHERE common_name = 'Neem'", String.class));
        assertEquals(0, count("SELECT COUNT(*) FROM tree_species WHERE source_url NOT LIKE 'https://%'"));
    }
}
