package com.ecopulse.water;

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
class WaterApiTest {

    private static final String DEVICE = "33333333-3333-3333-3333-333333333333";
    private static final String HEADER = "X-Device-Id";

    /** Full text from docs/thresholds.md section 2, typed out here on purpose (not copied from the DTO). */
    private static final String DISCLAIMER = "These values are simulated indicators, not a laboratory test. "
            + "Do not use them to decide whether water is safe to drink. If the status is Caution or Needs "
            + "further testing, have the water tested by an accredited laboratory.";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StationRepository stationRepository;
    @Autowired private WaterReadingRepository waterReadingRepository;
    @Autowired private ObjectMapper objectMapper;

    private Station station;
    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @BeforeEach
    void seedStation() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Water Test Station', 'Karachi', 'SINDH', 24.8607, 67.0011)");
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = 'Water Test Station'", Long.class);
        station = stationRepository.findById(id).orElseThrow();
    }

    private WaterReading reading(String ph, String tds, String turbidity, WaterLevel status, Duration ago) {
        return waterReadingRepository.save(new WaterReading(station, new BigDecimal(ph), new BigDecimal(tds),
                new BigDecimal(turbidity), status, "SIMULATED", now.minus(ago)));
    }

    private void setHomeStation() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"homeStationId\":" + station.getId()
                                + ",\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,\"waterAlertsEnabled\":true}"))
                .andExpect(status().isOk());
    }

    // ---------- W1 /water/latest ----------

    @Test
    void latest_withStationId_returnsNewestReadingInContractShape() throws Exception {
        reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofHours(2));
        WaterReading newest = reading("8.70", "300.0", "1.50", WaterLevel.CAUTION, Duration.ofMinutes(2));

        String json = mvc.perform(get("/api/v1/water/latest")
                        .header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(newest.getId()))
                .andExpect(jsonPath("$.station.id").value(station.getId()))
                .andExpect(jsonPath("$.station.name").value("Water Test Station"))
                .andExpect(jsonPath("$.ph").value(8.7))
                .andExpect(jsonPath("$.tdsMgL").value(300.0))
                .andExpect(jsonPath("$.turbidityNtu").value(1.5))
                .andExpect(jsonPath("$.status").value("CAUTION"))
                .andExpect(jsonPath("$.flags.length()").value(3))
                .andExpect(jsonPath("$.flags[0].parameter").value("PH"))
                .andExpect(jsonPath("$.flags[0].value").value(8.7))
                .andExpect(jsonPath("$.flags[0].level").value("CAUTION"))
                .andExpect(jsonPath("$.flags[0].note").value("Slightly above the recommended 6.5 – 8.5 range."))
                .andExpect(jsonPath("$.flags[1].parameter").value("TDS"))
                .andExpect(jsonPath("$.flags[1].level").value("NORMAL"))
                .andExpect(jsonPath("$.flags[2].parameter").value("TURBIDITY"))
                .andExpect(jsonPath("$.flags[2].level").value("NORMAL"))
                .andExpect(jsonPath("$.source").value("SIMULATED"))
                .andExpect(jsonPath("$.recordedAt").value(newest.getRecordedAt().toString()))
                .andReturn().getResponse().getContentAsString();

        // Exactly the fields in docs/api-contract.md W1, no more, no fewer.
        JsonNode body = objectMapper.readTree(json);
        Set<String> fields = new HashSet<>();
        body.fieldNames().forEachRemaining(fields::add);
        assertEquals(Set.of("id", "station", "ph", "tdsMgL", "turbidityNtu", "status", "flags",
                "disclaimer", "source", "recordedAt"), fields);
        Set<String> flagFields = new HashSet<>();
        body.get("flags").get(0).fieldNames().forEachRemaining(flagFields::add);
        assertEquals(Set.of("parameter", "value", "level", "note"), flagFields);
    }

    @Test
    void latest_disclaimerAlwaysPresent_evenWhenNormal() throws Exception {
        reading("7.20", "250.0", "1.00", WaterLevel.NORMAL, Duration.ofMinutes(1));

        mvc.perform(get("/api/v1/water/latest").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NORMAL"))
                .andExpect(jsonPath("$.disclaimer").value(DISCLAIMER));
    }

    @Test
    void latest_withoutStationId_usesHomeStation() throws Exception {
        setHomeStation();
        reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofMinutes(1));

        mvc.perform(get("/api/v1/water/latest").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.station.id").value(station.getId()));
    }

    @Test
    void latest_missingHeader_returns400MissingDeviceId() throws Exception {
        mvc.perform(get("/api/v1/water/latest").param("stationId", station.getId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void latest_noStationIdAndNoHomeStation_returns400() throws Exception {
        mvc.perform(get("/api/v1/water/latest").header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("stationId"));
    }

    @Test
    void latest_unknownStation_returns404() throws Exception {
        mvc.perform(get("/api/v1/water/latest").header(HEADER, DEVICE).param("stationId", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void latest_noReadingsYet_returns404() throws Exception {
        mvc.perform(get("/api/v1/water/latest").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    // ---------- W2 /water/history ----------

    @Test
    void history_returnsOnlyWindow_oldestFirst_eachWithDisclaimer() throws Exception {
        // Saved out of order on purpose; the 30-hour-old reading is outside the 24 h window.
        WaterReading oneHour = reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofHours(1));
        reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofHours(30));
        WaterReading threeHours = reading("6.20", "300.0", "1.00", WaterLevel.CAUTION, Duration.ofHours(3));
        WaterReading twoHours = reading("7.00", "1100.0", "1.00", WaterLevel.NEEDS_FURTHER_TESTING, Duration.ofHours(2));

        mvc.perform(get("/api/v1/water/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", "24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(threeHours.getId()))
                .andExpect(jsonPath("$[1].id").value(twoHours.getId()))
                .andExpect(jsonPath("$[2].id").value(oneHour.getId()))
                .andExpect(jsonPath("$[1].flags[1].level").value("NEEDS_FURTHER_TESTING"))
                .andExpect(jsonPath("$[0].disclaimer").value(DISCLAIMER))
                .andExpect(jsonPath("$[2].disclaimer").value(DISCLAIMER));
    }

    @Test
    void history_defaultsTo24HoursAndHomeStation() throws Exception {
        setHomeStation();
        reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofHours(23));
        reading("7.00", "300.0", "1.00", WaterLevel.NORMAL, Duration.ofHours(25));

        mvc.perform(get("/api/v1/water/history").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // 1 and 168 are the edges of the allowed range; 0 and 169 are just outside it.
    @ParameterizedTest(name = "hours={0} -> {1}")
    @CsvSource({"0,400", "1,200", "168,200", "169,400"})
    void history_hoursBoundaries(String hours, int expectedStatus) throws Exception {
        mvc.perform(get("/api/v1/water/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", hours))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void history_hoursOutOfRange_namesTheField() throws Exception {
        mvc.perform(get("/api/v1/water/history").header(HEADER, DEVICE)
                        .param("stationId", station.getId().toString())
                        .param("hours", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be between 1 and 168"));
    }

    @Test
    void history_missingHeader_returns400() throws Exception {
        mvc.perform(get("/api/v1/water/history").param("stationId", station.getId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }
}
