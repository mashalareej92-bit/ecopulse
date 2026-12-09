package com.ecopulse.plantation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** P1, P2 and P3. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class PlantationApiTest {

    private static final String DEVICE = "dddddddd-0000-4000-8000-000000000001";
    private static final String HEADER = "X-Device-Id";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpeciesRepository speciesRepository;
    @Autowired private PlantationLogRepository logRepository;

    private final LocalDate today = LocalDate.now(PlantationService.PAKISTAN);
    private Species neem;

    @BeforeEach
    void seed() {
        species("Siris", Region.POTOHAR, Season.SPRING);
        neem = species("Neem", Region.POTOHAR, Season.SPRING);
        species("Kikar", Region.POTOHAR, Season.MONSOON);
        species("Peelu", Region.SINDH, Season.SPRING);
    }

    private Species species(String name, Region region, Season season) {
        return speciesRepository.save(new Species(name, "نیم", name + " scientificus", "About " + name,
                WaterNeed.LOW, "https://example.org/" + name, Set.of(new Suitability(region, season))));
    }

    private static Set<String> fields(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    // ---------- P1 ----------

    @Test
    void regions_listsTheSixContractRegions() throws Exception {
        mvc.perform(get("/api/v1/plantation/regions").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].code").value("POTOHAR"))
                .andExpect(jsonPath("$[0].label").value("Potohar (Islamabad, Rawalpindi)"))
                .andExpect(jsonPath("$[1].code").value("PUNJAB_PLAINS"))
                .andExpect(jsonPath("$[5].code").value("NORTHERN"));
    }

    // ---------- P2 ----------

    @Test
    void recommendations_filtersByRegionAndSeason_inContractShape() throws Exception {
        String json = mvc.perform(get("/api/v1/plantation/recommendations").header(HEADER, DEVICE)
                        .param("region", "POTOHAR").param("season", "SPRING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.region").value("POTOHAR"))
                .andExpect(jsonPath("$.season").value("SPRING"))
                .andExpect(jsonPath("$.isPlantingSeasonNow")
                        .value(SeasonResolver.isPlantingTime(Season.SPRING, today)))
                .andExpect(jsonPath("$.species.length()").value(2))
                .andExpect(jsonPath("$.species[0].commonName").value("Neem")) // alphabetical
                .andExpect(jsonPath("$.species[1].commonName").value("Siris"))
                .andExpect(jsonPath("$.species[0].id").value(neem.getId()))
                .andExpect(jsonPath("$.species[0].urduName").value("نیم"))
                .andExpect(jsonPath("$.species[0].waterNeed").value("LOW"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        JsonNode body = objectMapper.readTree(json);
        // Additive: feasibility joined the response after the first version of this contract.
        assertEquals(Set.of("region", "season", "isPlantingSeasonNow", "advice", "species", "rainOutlook",
                "feasibility"), fields(body));
        assertEquals(true, body.get("rainOutlook").isNull()); // this device has no home station
        assertEquals(Set.of("id", "commonName", "urduName", "scientificName", "description", "waterNeed",
                "fit", "fitReasons", "plantingContext"), fields(body.get("species").get(0)));
        assertEquals(PlantationService.advice(Season.SPRING,
                SeasonResolver.isPlantingTime(Season.SPRING, today), false), body.get("advice").asText());
    }

    @Test
    void recommendations_withoutSeason_usesTheCurrentOrNextOne() throws Exception {
        SeasonResolver.PlantingSeason expected = SeasonResolver.resolve(today);

        mvc.perform(get("/api/v1/plantation/recommendations").header(HEADER, DEVICE).param("region", "POTOHAR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.season").value(expected.season().name()))
                .andExpect(jsonPath("$.isPlantingSeasonNow").value(expected.now()));
    }

    @Test
    void recommendations_nothingForTheRegion_isEmptyAndSaysSo() throws Exception {
        mvc.perform(get("/api/v1/plantation/recommendations").header(HEADER, DEVICE).param("region", "NORTHERN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.species.length()").value(0))
                .andExpect(jsonPath("$.advice").value(org.hamcrest.Matchers.containsString("No species are listed")))
                .andExpect(jsonPath("$.advice").value(org.hamcrest.Matchers.endsWith(PlantationService.DISCLAIMER)));
    }

    @ParameterizedTest(name = "region={0} season={1}")
    @CsvSource({"MARS,SPRING,region", "potohar,SPRING,region", "POTOHAR,WINTER,season"})
    void recommendations_badRegionOrSeason_returns400(String region, String season, String field) throws Exception {
        mvc.perform(get("/api/v1/plantation/recommendations").header(HEADER, DEVICE)
                        .param("region", region).param("season", season))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void recommendations_withoutRegion_returns400() throws Exception {
        mvc.perform(get("/api/v1/plantation/recommendations").header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("region"));
    }

    // ---------- P3 ----------

    private Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("speciesId", neem.getId());
        body.put("treeCount", 5);
        body.put("locationName", "  F-9 Park ");
        body.put("plantedOn", today.toString());
        return body;
    }

    private ResultActions postLog(Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/v1/plantation/logs").header(HEADER, DEVICE)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    @Test
    void log_created_returns201InContractShape_withNullsForWhatWasLeftOut() throws Exception {
        String json = postLog(body())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.species.id").value(neem.getId()))
                .andExpect(jsonPath("$.species.commonName").value("Neem"))
                .andExpect(jsonPath("$.treeCount").value(5))
                .andExpect(jsonPath("$.locationName").value("F-9 Park"))
                .andExpect(jsonPath("$.plantedOn").value(today.toString()))
                .andReturn().getResponse().getContentAsString();

        JsonNode created = objectMapper.readTree(json);
        assertEquals(Set.of("id", "species", "treeCount", "locationName", "latitude", "longitude", "plantedOn",
                "notes", "createdAt"), fields(created));
        assertEquals(true, created.get("latitude").isNull() && created.get("notes").isNull());
    }

    @Test
    void log_keepsCoordinatesAndNotes() throws Exception {
        Map<String, Object> body = body();
        body.put("latitude", 33.70001234);
        body.put("longitude", 73.03);
        body.put("notes", "Along the north wall");

        postLog(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.latitude").value(33.700012))
                .andExpect(jsonPath("$.longitude").value(73.03))
                .andExpect(jsonPath("$.notes").value("Along the north wall"));
    }

    @Test
    void log_theStoredDateIsTheDateSent_inPakistanTime() throws Exception {
        TimeZone before = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone(PlantationService.PAKISTAN));
        try {
            Map<String, Object> body = body();
            body.put("plantedOn", "2026-03-15");
            postLog(body).andExpect(status().isCreated());
            logRepository.flush();

            assertEquals("2026-03-15", jdbc.queryForObject(
                    "SELECT CAST(planted_on AS VARCHAR) FROM plantation_log", String.class));
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test
    void log_unknownSpecies_returns404() throws Exception {
        Map<String, Object> body = body();
        body.put("speciesId", 999999);

        postLog(body).andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(nullValues = "NULL", value = {
            "speciesId, NULL", "treeCount, NULL", "treeCount, 0", "treeCount, 10001", "treeCount, 2.5",
            "locationName, NULL", "locationName, 'x'", "locationName, '   '",
            "latitude, 91", "longitude, -181", "plantedOn, NULL", "plantedOn, 1999-12-31"})
    void log_invalidField_returns400(String field, String value) throws Exception {
        Map<String, Object> body = body();
        body.put(field, value);

        postLog(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void log_tooLongNotes_andFutureDate_return400() throws Exception {
        Map<String, Object> notes = body();
        notes.put("notes", "n".repeat(501));
        postLog(notes).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("notes"));

        Map<String, Object> future = body();
        future.put("plantedOn", today.plusDays(1).toString());
        postLog(future).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("plantedOn"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "10000"})
    void log_treeCountLimitsAreAllowed(String count) throws Exception {
        Map<String, Object> body = body();
        body.put("treeCount", Integer.parseInt(count));
        body.put("plantedOn", "2000-01-01");

        postLog(body).andExpect(status().isCreated());
    }

    // ---------- device id ----------

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/plantation/regions", "/api/v1/plantation/recommendations?region=MARS"})
    void get_missingDeviceId_returns400(String url) throws Exception {
        mvc.perform(get(url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void log_missingDeviceId_isReportedBeforeTheBody() throws Exception {
        mvc.perform(post("/api/v1/plantation/logs").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }
}
