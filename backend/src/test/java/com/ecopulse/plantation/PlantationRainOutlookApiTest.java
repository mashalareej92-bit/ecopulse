package com.ecopulse.plantation;

import com.ecopulse.rainwater.DailyRainfall;
import com.ecopulse.rainwater.ForecastResult;
import com.ecopulse.rainwater.WeatherClient;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P2's optional rainOutlook. The weather client is a mock, so nothing goes to the internet.
 * Each test uses its own station coordinates, because the forecast cache is shared by the Spring context
 * (and its clear() belongs to the rainwater package).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class PlantationRainOutlookApiTest {

    private static final String DEVICE = "dddddddd-0000-4000-8000-0000000000aa";
    private static final String HEADER = "X-Device-Id";
    private static final String URL = "/api/v1/plantation/recommendations";

    @MockitoBean private WeatherClient weatherClient;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private SpeciesRepository speciesRepository;

    @BeforeEach
    void seedSpecies() {
        speciesRepository.save(new Species("Neem", "نیم", "Azadirachta indica", "About Neem", WaterNeed.LOW,
                "https://example.org/neem", Set.of(new Suitability(Region.SINDH, Season.SPRING))));
    }

    /** Adds a station and makes it the device's home station. */
    private void homeStationAt(String name, double lat, double lon) throws Exception {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) VALUES (?, 'Test', 'SINDH', ?, ?)",
                name, lat, lon);
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = ?", Long.class, name);
        mvc.perform(put("/api/v1/users/me/settings").header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"homeStationId\":" + id
                                + ",\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,\"waterAlertsEnabled\":true}"))
                .andExpect(status().isOk());
    }

    private JsonNode recommendations() throws Exception {
        String json = mvc.perform(get(URL).header(HEADER, DEVICE).param("region", "SINDH").param("season", "SPRING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.species.length()").value(1))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(json);
    }

    private static DailyRainfall day(int offset, String mm) {
        return new DailyRainfall(LocalDate.of(2026, 7, 1).plusDays(offset), new BigDecimal(mm));
    }

    @Test
    void homeStationWithRainForecast_addsWetOutlookWithTheSevenDayTotal() throws Exception {
        homeStationAt("Rain Test Karachi", 24.8607, 67.0011);
        when(weatherClient.fetchDailyRainfall(24.8607, 67.0011, 7)).thenReturn(new ForecastResult(List.of(
                day(0, "4.5"), day(1, "0"), day(2, "8.0"), day(3, "0"), day(4, "0"), day(5, "0"), day(6, "0"))));

        JsonNode outlook = recommendations().get("rainOutlook");

        assertEquals(Set.of("level", "totalRainMm7d"), fieldNames(outlook));
        assertEquals("WET", outlook.get("level").asText());
        assertEquals(0, new BigDecimal("12.5").compareTo(outlook.get("totalRainMm7d").decimalValue()));
        verify(weatherClient).fetchDailyRainfall(24.8607, 67.0011, 7);
    }

    @Test
    void homeStationWithLittleRain_addsDryOutlook() throws Exception {
        homeStationAt("Rain Test Hyderabad", 25.3960, 68.3578);
        when(weatherClient.fetchDailyRainfall(25.396, 68.3578, 7)).thenReturn(new ForecastResult(List.of(
                day(0, "0.5"), day(1, "1.0"))));

        JsonNode outlook = recommendations().get("rainOutlook");

        assertEquals("DRY", outlook.get("level").asText());
        assertEquals(0, new BigDecimal("1.5").compareTo(outlook.get("totalRainMm7d").decimalValue()));
    }

    @Test
    void noHomeStation_rainOutlookIsNull_andWeatherIsNotCalled() throws Exception {
        JsonNode body = recommendations();

        assertTrue(body.has("rainOutlook"), "optional fields are sent as null, never omitted");
        assertTrue(body.get("rainOutlook").isNull());
        verifyNoInteractions(weatherClient);
    }

    @Test
    void weatherUnavailable_p2StillAnswers_withNullRainOutlook() throws Exception {
        homeStationAt("Rain Test Sukkur", 27.7052, 68.8574);
        when(weatherClient.fetchDailyRainfall(anyDouble(), anyDouble(), anyInt()))
                .thenThrow(new IllegalStateException("Open-Meteo timed out"));

        JsonNode body = recommendations();

        assertTrue(body.has("rainOutlook"));
        assertTrue(body.get("rainOutlook").isNull());
        assertEquals("SINDH", body.get("region").asText());
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new java.util.HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
