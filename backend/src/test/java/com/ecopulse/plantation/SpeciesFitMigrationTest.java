package com.ecopulse.plantation;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the real migration scripts, in order, with Flyway on a throwaway in-memory database. The other tests build
 * their schema from the entities with Flyway switched off, so without this nothing would check V6 itself.
 * The scripts are MySQL; H2 in MySQL mode runs them, which is as close as a test without a MySQL server gets.
 */
class SpeciesFitMigrationTest {

    private static DataSource freshDatabase(String name) {
        return new DriverManagerDataSource(
                "jdbc:h2:mem:" + name + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
    }

    /**
     * The real migration files, byte for byte, except V4: it only seeds demo reports and uses MySQL-only functions
     * (UTC_TIMESTAMP) that H2 does not have. Nothing in V5 or V6 depends on it.
     */
    private Flyway flyway(DataSource db, String target) throws IOException {
        if (scripts == null) {
            scripts = Files.createTempDirectory("migrations");
            try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
                for (Path file : files.filter(f -> !f.getFileName().toString().startsWith("V4__")).toList()) {
                    Files.copy(file, scripts.resolve(file.getFileName()));
                }
            }
        }
        return Flyway.configure().dataSource(db).locations("filesystem:" + scripts)
                .outOfOrder(true).target(target).load();
    }

    private Path scripts;

    @Test
    void v6_fillsEveryOfThe24Species_withValidValues() throws Exception {
        DataSource db = freshDatabase("fit_full");
        flyway(db, "latest").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT scientific_name, pollution_tolerance, soil_suitability, planting_context FROM tree_species");

        assertEquals(24, rows.size());
        for (Map<String, Object> row : rows) {
            String name = (String) row.get("scientific_name");
            assertTrue(Set.of("LOW", "MEDIUM", "HIGH").contains(row.get("pollution_tolerance")), name);
            Set<Soil> soils = CsvEnumSets.read((String) row.get("soil_suitability"), Soil.class);
            Set<PlantingContext> contexts = CsvEnumSets.read((String) row.get("planting_context"), PlantingContext.class);
            assertFalse(soils.isEmpty(), name + " has no soil");
            assertFalse(contexts.isEmpty(), name + " has no planting place");
            // Every name in the column is a real enum value: nothing was lost in parsing.
            assertEquals(((String) row.get("soil_suitability")).split(",").length, soils.size(), name);
            assertEquals(((String) row.get("planting_context")).split(",").length, contexts.size(), name);
        }
    }

    @Test
    void v6_hasAtLeastOneSpeciesOfEachToleranceAndEverySoilAndPlace() throws Exception {
        DataSource db = freshDatabase("fit_spread");
        flyway(db, "latest").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        assertEquals(Set.of("LOW", "MEDIUM", "HIGH"), Set.copyOf(
                jdbc.queryForList("SELECT DISTINCT pollution_tolerance FROM tree_species", String.class)));
        String soils = String.join(",", jdbc.queryForList("SELECT soil_suitability FROM tree_species", String.class));
        for (Soil s : Soil.values()) assertTrue(soils.contains(s.name()), s.name());
        String places = String.join(",", jdbc.queryForList("SELECT planting_context FROM tree_species", String.class));
        for (PlantingContext c : PlantingContext.values()) assertTrue(places.contains(c.name()), c.name());
        // A few well-known ones, as a sanity check of the mapping by scientific name.
        assertEquals("HIGH", jdbc.queryForObject(
                "SELECT pollution_tolerance FROM tree_species WHERE scientific_name = 'Azadirachta indica'", String.class));
        assertEquals("LOW", jdbc.queryForObject(
                "SELECT pollution_tolerance FROM tree_species WHERE scientific_name = 'Citrus limon'", String.class));
    }

    @Test
    void v6_isSafeOnAnExistingDatabase_rowsKeepWorking_withDefaults() throws Exception {
        DataSource db = freshDatabase("fit_existing");
        flyway(db, "5").migrate();                          // the database as it was before V6
        JdbcTemplate jdbc = new JdbcTemplate(db);
        jdbc.update("INSERT INTO tree_species (common_name, scientific_name, description, water_need, source_url) "
                + "VALUES ('Custom', 'Custom plantus', 'Added by hand', 'LOW', 'https://example.org')");
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM tree_species", Long.class);

        flyway(db, "latest").migrate();                     // V6 on top

        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM tree_species", Long.class));
        Map<String, Object> custom = jdbc.queryForMap(
                "SELECT pollution_tolerance, soil_suitability, planting_context FROM tree_species "
                        + "WHERE scientific_name = 'Custom plantus'");
        assertEquals("MEDIUM", custom.get("pollution_tolerance"));   // not in the V6 list: the default
        assertEquals("", custom.get("soil_suitability"));            // unknown, so no soil effect
        assertEquals("", custom.get("planting_context"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version = '6' AND success = TRUE",
                Integer.class));
    }

    @Test
    void v6_rejectsAnInvalidTolerance() throws Exception {
        DataSource db = freshDatabase("fit_check");
        flyway(db, "latest").migrate();
        JdbcTemplate jdbc = new JdbcTemplate(db);

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> jdbc.update(
                "UPDATE tree_species SET pollution_tolerance = 'EXTREME' WHERE scientific_name = 'Azadirachta indica'"));
    }

    @Test
    void migrationsStillRunInOrder_withV6Last() throws Exception {
        DataSource db = freshDatabase("fit_order");
        flyway(db, "latest").migrate();

        List<String> versions = new JdbcTemplate(db).queryForList(
                "SELECT version FROM flyway_schema_history WHERE version IS NOT NULL ORDER BY installed_rank", String.class);
        assertEquals("6", versions.get(versions.size() - 1));
        assertTrue(versions.containsAll(List.of("1", "2", "3", "5", "6")), versions.toString());
    }
}
