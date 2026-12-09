package com.ecopulse.plantation;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.rainwater.DailyRainfall;
import com.ecopulse.rainwater.ForecastResult;
import com.ecopulse.rainwater.WeatherClient;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P2 with the area-aware fit: home station air, rain outlook and soil. Weather is a mock and air readings are
 * rows in the test database, so nothing uses the internet. Whether it is planting season depends on today's date,
 * so expectations are computed from the same SeasonResolver the service uses.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class PlantationFitApiTest {

    private static final String DEVICE = "dddddddd-0000-4000-8000-0000000000bb";
    private static final String HEADER = "X-Device-Id";
    private static final String URL = "/api/v1/plantation/recommendations";

    @MockitoBean private WeatherClient weatherClient;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpeciesRepository speciesRepository;
    @Autowired private StationRepository stationRepository;
    @Autowired private AirReadingRepository airRepository;

    private static final java.util.concurrent.atomic.AtomicInteger STATIONS =
            new java.util.concurrent.atomic.AtomicInteger();

    private final LocalDate today = LocalDate.now(PlantationService.PAKISTAN);
    private final Season season = Season.SPRING;
    private final boolean inSeason = SeasonResolver.isPlantingTime(Season.SPRING, today);
    private Station station;

    @BeforeEach
    void seedSpecies() {
        Set<Suitability> sindhSpring = Set.of(new Suitability(Region.SINDH, Season.SPRING));
        // Hardy roadside tree, little water.
        speciesRepository.save(new Species("Neem", "نیم", "Azadirachta indica", "About Neem", WaterNeed.LOW,
                "https://example.org/neem", sindhSpring, PollutionTolerance.HIGH,
                Set.of(Soil.SANDY, Soil.LOAMY), Set.of(PlantingContext.ROADSIDE, PlantingContext.HOME_GARDEN)));
        // Sensitive garden fruit tree.
        speciesRepository.save(new Species("Lemon", "لیموں", "Citrus limon", "About Lemon", WaterNeed.MEDIUM,
                "https://example.org/lemon", sindhSpring, PollutionTolerance.LOW,
                Set.of(Soil.SANDY, Soil.LOAMY), Set.of(PlantingContext.HOME_GARDEN)));
        // Thirsty waterside tree.
        speciesRepository.save(new Species("Arjun", "ارجن", "Terminalia arjuna", "About Arjun", WaterNeed.HIGH,
                "https://example.org/arjun", sindhSpring, PollutionTolerance.MEDIUM,
                Set.of(Soil.LOAMY, Soil.CLAY), Set.of(PlantingContext.WATERSIDE, PlantingContext.PARK)));
    }

    private void homeStation(String name) throws Exception {
        // Unique coordinates per station: the forecast cache is shared by the Spring context, keyed by them.
        int n = STATIONS.incrementAndGet();
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) VALUES (?, 'Test', 'SINDH', ?, ?)",
                name, 5.0 + n * 0.137, 40.0 + n * 0.211);
        station = stationRepository.findById(jdbc.queryForObject(
                "SELECT id FROM station WHERE name = ?", Long.class, name)).orElseThrow();
        mvc.perform(put("/api/v1/users/me/settings").header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"homeStationId\":" + station.getId()
                                + ",\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,\"waterAlertsEnabled\":true}"))
                .andExpect(status().isOk());
    }

    private void air(AirQualityCategory category, Duration age) {
        airRepository.save(new AirReading(station, new BigDecimal("40.0"), new BigDecimal("80.0"), category,
                "SIMULATED", Instant.now().minus(age)));
    }

    private void forecast(String perDayMm) {
        List<DailyRainfall> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) days.add(new DailyRainfall(today.plusDays(i), new BigDecimal(perDayMm)));
        when(weatherClient.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt())).thenReturn(new ForecastResult(days));
    }

    private JsonNode p2(String... extraParams) throws Exception {
        MockHttpServletRequestBuilder request = get(URL).header(HEADER, DEVICE)
                .param("region", "SINDH").param("season", season.name());
        for (int i = 0; i < extraParams.length; i += 2) request.param(extraParams[i], extraParams[i + 1]);
        return objectMapper.readTree(mvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static JsonNode species(JsonNode body, String name) {
        for (JsonNode s : body.get("species")) {
            if (name.equals(s.get("commonName").asText())) return s;
        }
        throw new AssertionError("no " + name);
    }

    private static List<String> order(JsonNode body) {
        List<String> names = new ArrayList<>();
        body.get("species").forEach(s -> names.add(s.get("commonName").asText()));
        return names;
    }

    private static Set<String> reasons(JsonNode species) {
        Set<String> codes = new java.util.HashSet<>();
        species.get("fitReasons").forEach(r -> codes.add(r.asText()));
        return codes;
    }

    // ---------- no home station ----------

    @Test
    void noHomeStation_airAndRainAreSkipped_andTheResponseSaysSo() throws Exception {
        JsonNode body = p2();

        JsonNode f = body.get("feasibility");
        assertFalse(f.get("homeStationUsed").asBoolean());
        assertFalse(f.get("airQualityUsed").asBoolean());
        assertFalse(f.get("rainOutlookUsed").asBoolean());
        assertTrue(f.get("summary").asText().contains("no home station is set"), f.get("summary").asText());
        assertTrue(body.get("rainOutlook").isNull());
        // Only the season is known, so every species scores the same and the order is alphabetical.
        assertEquals(List.of("Arjun", "Lemon", "Neem"), order(body));
        for (JsonNode s : body.get("species")) {
            assertEquals(inSeason ? "GOOD_FIT" : "POSSIBLE", s.get("fit").asText());
            assertEquals(1, s.get("fitReasons").size());
        }
    }

    @Test
    void theNewFieldsAreAdditive_theOldOnesAreUnchanged() throws Exception {
        JsonNode neem = species(p2(), "Neem");

        assertEquals("Azadirachta indica", neem.get("scientificName").asText());
        assertEquals("LOW", neem.get("waterNeed").asText());
        assertEquals("نیم", neem.get("urduName").asText());
        assertEquals(List.of("ROADSIDE", "HOME_GARDEN"),   // in the order ROADSIDE, HOME_GARDEN, PARK, WATERSIDE
                objectMapper.convertValue(neem.get("plantingContext"), List.class));
    }

    // ---------- air ----------

    @Test
    void pollutedAir_favoursTheTolerantSpecies_andRulesOutTheSensitiveOne() throws Exception {
        homeStation("Fit Polluted Karachi");
        air(AirQualityCategory.UNHEALTHY, Duration.ofMinutes(5));
        forecast("1.0");   // 7 mm over the week: moderate, so rain plays no part

        JsonNode body = p2();

        assertTrue(body.get("feasibility").get("airQualityUsed").asBoolean());
        assertEquals("Neem", order(body).get(0));
        assertEquals("Lemon", order(body).get(2));
        JsonNode neem = species(body, "Neem");
        assertTrue(reasons(neem).contains("TOLERATES_POLLUTION"));
        assertEquals(inSeason ? "GOOD_FIT" : "POSSIBLE", neem.get("fit").asText());
        JsonNode lemon = species(body, "Lemon");
        assertTrue(reasons(lemon).contains("SENSITIVE_TO_POLLUTION"));
        assertEquals("NOT_RECOMMENDED_NOW", lemon.get("fit").asText());
        assertTrue(body.get("feasibility").get("summary").asText().contains("air quality Unhealthy"));
    }

    @Test
    void cleanAir_hasNoEffectOnTheOrder() throws Exception {
        homeStation("Fit Clean Karachi");
        air(AirQualityCategory.GOOD, Duration.ofMinutes(5));
        forecast("1.0");

        JsonNode body = p2();

        assertEquals(List.of("Arjun", "Lemon", "Neem"), order(body));
        for (JsonNode s : body.get("species")) {
            assertFalse(reasons(s).contains("SENSITIVE_TO_POLLUTION") || reasons(s).contains("TOLERATES_POLLUTION"));
        }
        assertTrue(body.get("feasibility").get("summary").asText().contains("air quality Good"));
    }

    @Test
    void anOldAirReading_isNotUsed() throws Exception {
        homeStation("Fit Stale Karachi");
        air(AirQualityCategory.HAZARDOUS, Duration.ofHours(10));
        forecast("1.0");

        JsonNode body = p2();

        assertFalse(body.get("feasibility").get("airQualityUsed").asBoolean());
        assertTrue(body.get("feasibility").get("summary").asText().contains("No recent air reading"));
        assertEquals(List.of("Arjun", "Lemon", "Neem"), order(body));
    }

    @Test
    void aHomeStationWithNoAirReadingYet_stillAnswers() throws Exception {
        homeStation("Fit NoAir Karachi");
        forecast("1.0");

        JsonNode body = p2();

        assertFalse(body.get("feasibility").get("airQualityUsed").asBoolean());
        assertTrue(body.get("feasibility").get("rainOutlookUsed").asBoolean());
    }

    // ---------- rain ----------

    @Test
    void aDryWeek_penalisesTheThirstySpecies() throws Exception {
        homeStation("Fit Dry Karachi");
        forecast("0.0");

        JsonNode body = p2();

        assertTrue(reasons(species(body, "Arjun")).contains("NEEDS_WATER_DRY_WEEK"));
        assertTrue(reasons(species(body, "Neem")).contains("DROUGHT_HARDY"));
        assertEquals("Neem", order(body).get(0));
        assertEquals("Arjun", order(body).get(2));
        assertEquals(inSeason ? "CAUTION" : "PLAN_AHEAD", body.get("feasibility").get("level").asText());
    }

    @Test
    void aWetWeek_slightlyHelpsTheSpeciesThatUseWater() throws Exception {
        homeStation("Fit Wet Karachi");
        forecast("3.0");   // 21 mm

        JsonNode body = p2();

        assertTrue(reasons(species(body, "Arjun")).contains("RAIN_EXPECTED"));
        assertFalse(reasons(species(body, "Neem")).contains("RAIN_EXPECTED"));
    }

    @Test
    void weatherUnavailable_neverFailsP2() throws Exception {
        homeStation("Fit NoWeather Karachi");
        air(AirQualityCategory.UNHEALTHY, Duration.ofMinutes(5));
        when(weatherClient.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt()))
                .thenThrow(new RuntimeException("Open-Meteo is down"));

        JsonNode body = p2();

        assertTrue(body.get("rainOutlook").isNull());
        assertFalse(body.get("feasibility").get("rainOutlookUsed").asBoolean());
        assertTrue(body.get("feasibility").get("airQualityUsed").asBoolean(), "air still counts");
        assertTrue(body.get("feasibility").get("summary").asText().contains("rain forecast was not available"));
        assertEquals("Neem", order(body).get(0));
    }

    // ---------- soil ----------

    @Test
    void aChosenSoil_boostsTheSpeciesThatSuitIt_andMarksThePoorOnes() throws Exception {
        JsonNode body = p2("soil", "CLAY");

        assertTrue(body.get("feasibility").get("soilUsed").asBoolean());
        assertTrue(reasons(species(body, "Arjun")).contains("SUITS_SOIL"));
        assertTrue(reasons(species(body, "Neem")).contains("POOR_SOIL_MATCH"));
        assertEquals("Arjun", order(body).get(0));
        assertTrue(body.get("feasibility").get("summary").asText().contains("clay soil chosen"));
    }

    @Test
    void noSoilParameter_isNotSure_andChangesNothing() throws Exception {
        JsonNode body = p2();

        assertFalse(body.get("feasibility").get("soilUsed").asBoolean());
        for (JsonNode s : body.get("species")) {
            assertFalse(reasons(s).contains("SUITS_SOIL") || reasons(s).contains("POOR_SOIL_MATCH"));
        }
    }

    @Test
    void anUnknownSoil_isAValidationError() throws Exception {
        for (String bad : new String[]{"ROCKY", "clay", "SANDY,CLAY"}) {   // an empty soil means "not sure"
            mvc.perform(get(URL).header(HEADER, DEVICE).param("region", "SINDH").param("soil", bad))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("soil"));
        }
    }

    // ---------- the verdict and reasons are always there ----------

    @Test
    void everySpecies_hasAVerdict_oneToThreeReasons_andAPlantingContext() throws Exception {
        homeStation("Fit Shape Karachi");
        air(AirQualityCategory.UNHEALTHY, Duration.ofMinutes(5));
        forecast("0.0");

        for (JsonNode s : p2("soil", "SANDY").get("species")) {
            assertTrue(Set.of("GOOD_FIT", "POSSIBLE", "NOT_RECOMMENDED_NOW").contains(s.get("fit").asText()));
            int reasons = s.get("fitReasons").size();
            assertTrue(reasons >= 1 && reasons <= 3, "reasons: " + reasons);
            assertFalse(s.get("plantingContext").isEmpty());
        }
    }

    @Test
    void anotherRegionsSpeciesAreNotReturned() throws Exception {
        JsonNode body = objectMapper.readTree(mvc.perform(get(URL).header(HEADER, DEVICE)
                        .param("region", "NORTHERN").param("season", "SPRING")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertEquals(0, body.get("species").size());
        assertTrue(body.get("feasibility").has("level"));
    }
}
