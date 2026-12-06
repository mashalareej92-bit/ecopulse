package com.ecopulse.air;

import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class AirApiTest {

    private static final String DEVICE = "22222222-2222-2222-2222-222222222222";
    private static final String HEADER = "X-Device-Id";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StationRepository stationRepository;
    @Autowired private AirReadingRepository airReadingRepository;
    @Autowired private ObjectMapper objectMapper;

    private Station station;
    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @BeforeEach
    void seedStation() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Air Test Station', 'Lahore', 'PUNJAB_PLAINS', 31.5204, 74.3587)");
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = 'Air Test Station'", Long.class);
        station = stationRepository.findById(id).orElseThrow();
    }

    private AirReading reading(String pm25, String pm10, AirQualityCategory category, Duration ago) {
        return airReadingRepository.save(new AirReading(station, new BigDecimal(pm25), new BigDecimal(pm10),
                category, "SIMULATED", now.minus(ago)));
    }

    private void setHomeStation() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"homeStationId\":" + station.getId()
                                + ",\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,\"waterAlertsEnabled\":true}"))
                .andExpect(status().isOk());
    }

    // ---------- Q1 /air/latest ----------

    @Test
    void latest_withStationId_returnsNewestReadingInContractShape() throws Exception {
        reading("20.0", "60.0", AirQualityCategory.MODERATE, Duration.ofHours(2));
        AirReading newest = reading("60.0", "100.0", AirQualityCategory.UNHEALTHY, Duration.ofMinutes(2));

        String json = mvc.perform(get("/api/v1/air/latest")
                        .header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newest.getId()))
                .andExpect(jsonPath("$.station.id").value(station.getId()))
                .andExpect(jsonPath("$.station.name").value("Air Test Station"))
                .andExpect(jsonPath("$.pm25").value(60.0))
                .andExpect(jsonPath("$.pm10").value(100.0))
                .andExpect(jsonPath("$.category").value("UNHEALTHY"))
                .andExpect(jsonPath("$.healthAdvice[0]").value("Everyone should reduce prolonged outdoor exertion."))
                .andExpect(jsonPath("$.healthAdvice.length()").value(3))
                .andExpect(jsonPath("$.source").value("SIMULATED"))
                .andExpect(jsonPath("$.recordedAt").value(newest.getRecordedAt().toString()))
                .andReturn().getResponse().getContentAsString();

        // Exactly the fields in docs/api-contract.md Q1, no more, no fewer.
        JsonNode body = objectMapper.readTree(json);
        Set<String> fields = new HashSet<>();
        body.fieldNames().forEachRemaining(fields::add);
        assertEquals(Set.of("id", "station", "pm25", "pm10", "category", "healthAdvice", "source", "recordedAt"),
                fields);
    }

    @Test
    void latest_withoutStationId_usesHomeStation() throws Exception {
        setHomeStation();
        reading("8.0", "30.0", AirQualityCategory.GOOD, Duration.ofMinutes(1));

        mvc.perform(get("/api/v1/air/latest").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.station.id").value(station.getId()))
                .andExpect(jsonPath("$.category").value("GOOD"));
    }

    @Test
    void latest_missingHeader_returns400MissingDeviceId() throws Exception {
        mvc.perform(get("/api/v1/air/latest").param("stationId", station.getId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void latest_noStationIdAndNoHomeStation_returns400() throws Exception {
        mvc.perform(get("/api/v1/air/latest").header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("stationId"));
    }

    @Test
    void latest_unknownStation_returns404() throws Exception {
        mvc.perform(get("/api/v1/air/latest").header(HEADER, DEVICE).param("stationId", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void latest_noReadingsYet_returns404() throws Exception {
        mvc.perform(get("/api/v1/air/latest").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void latest_stationIdNotANumber_returns400() throws Exception {
        mvc.perform(get("/api/v1/air/latest").header(HEADER, DEVICE).param("stationId", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("stationId"));
    }

    // ---------- Q2 /air/history ----------

    @Test
    void history_returnsOnlyWindow_oldestFirst() throws Exception {
        // Saved out of order on purpose; the 30-hour-old reading is outside the 24 h window.
        AirReading oneHour = reading("30.0", "80.0", AirQualityCategory.MODERATE, Duration.ofHours(1));
        reading("90.0", "150.0", AirQualityCategory.UNHEALTHY, Duration.ofHours(30));
        AirReading threeHours = reading("10.0", "40.0", AirQualityCategory.MODERATE, Duration.ofHours(3));
        AirReading twoHours = reading("50.0", "120.0", AirQualityCategory.UNHEALTHY_SENSITIVE, Duration.ofHours(2));

        mvc.perform(get("/api/v1/air/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", "24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(threeHours.getId()))
                .andExpect(jsonPath("$[1].id").value(twoHours.getId()))
                .andExpect(jsonPath("$[2].id").value(oneHour.getId()))
                .andExpect(jsonPath("$[0].healthAdvice").isArray())
                .andExpect(jsonPath("$[2].source").value("SIMULATED"));
    }

    @Test
    void history_defaultsTo24HoursAndHomeStation() throws Exception {
        setHomeStation();
        reading("30.0", "80.0", AirQualityCategory.MODERATE, Duration.ofHours(23));
        reading("30.0", "80.0", AirQualityCategory.MODERATE, Duration.ofHours(25));

        mvc.perform(get("/api/v1/air/history").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // 1 and 168 are the edges of the allowed range; 0 and 169 are just outside it.
    @ParameterizedTest(name = "hours={0} -> {1}")
    @CsvSource({"0,400", "1,200", "168,200", "169,400"})
    void history_hoursBoundaries(String hours, int expectedStatus) throws Exception {
        mvc.perform(get("/api/v1/air/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", hours))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void history_hoursOutOfRange_namesTheField() throws Exception {
        mvc.perform(get("/api/v1/air/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", "169"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be between 1 and 168"));
    }

    @Test
    void history_missingHeader_returns400BeforeParameterValidation() throws Exception {
        mvc.perform(get("/api/v1/air/history").param("hours", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void history_noStationIdAndNoHomeStation_returns400() throws Exception {
        mvc.perform(get("/api/v1/air/history").header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("stationId"));
    }
}
