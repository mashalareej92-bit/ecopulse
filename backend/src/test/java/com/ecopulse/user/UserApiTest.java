package com.ecopulse.user;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back, so tests never affect each other
class UserApiTest {

    private static final String DEVICE = "11111111-1111-1111-1111-111111111111";
    private static final String HEADER = "X-Device-Id";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private long stationId;

    @BeforeEach
    void seedStation() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Test Station', 'Islamabad', 'POTOHAR', 33.6844, 73.0479)");
        stationId = jdbc.queryForObject("SELECT id FROM station WHERE name = 'Test Station'", Long.class);
    }

    private String body(String name, long station, String pm25, String pm10) {
        return "{\"displayName\":\"" + name + "\",\"homeStationId\":" + station
                + ",\"pm25Threshold\":" + pm25 + ",\"pm10Threshold\":" + pm10
                + ",\"waterAlertsEnabled\":true}";
    }

    // ---------- stations ----------

    @Test
    void stations_needNoHeader() throws Exception {
        mvc.perform(get("/api/v1/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Test Station"));
    }

    // ---------- device id ----------

    @Test
    void me_missingHeader_returns400MissingDeviceId() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void me_notAUuid_returns400InvalidDeviceId() throws Exception {
        mvc.perform(get("/api/v1/users/me").header(HEADER, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DEVICE_ID"));
    }

    @Test
    void me_newDevice_createsProfileWithDefaults() throws Exception {
        mvc.perform(get("/api/v1/users/me").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").isEmpty())
                .andExpect(jsonPath("$.homeStation").isEmpty())
                .andExpect(jsonPath("$.pm25Threshold").value(55.5))
                .andExpect(jsonPath("$.waterAlertsEnabled").value(true));
    }

    @Test
    void me_sameDeviceTwice_createsOnlyOneUser() throws Exception {
        mvc.perform(get("/api/v1/users/me").header(HEADER, DEVICE)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me").header(HEADER, DEVICE)).andExpect(status().isOk());

        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        assertEquals(1, count);
    }

    // ---------- settings ----------

    @Test
    void settings_valid_returns200AndSavesChanges() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Mashal", stationId, "60.0", "200.0")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Mashal"))
                .andExpect(jsonPath("$.homeStation.id").value(stationId))
                .andExpect(jsonPath("$.pm25Threshold").value(60.0));

        mvc.perform(get("/api/v1/users/me").header(HEADER, DEVICE))
                .andExpect(jsonPath("$.displayName").value("Mashal"));
    }

    // Boundary tests: 1 and 999 are the edges of the allowed range 1-999.
    @ParameterizedTest
    @CsvSource({"1,200", "999,200", "0,400", "1000,400"})
    void settings_pm25Boundaries(String pm25, int expectedStatus) throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Mashal", stationId, pm25, "200.0")))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void settings_shortNameAndBadThreshold_returnsTwoFieldErrors() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("M", stationId, "0", "200.0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void settings_unknownStation_returns404() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Mashal", 999999, "60.0", "200.0")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void settings_missingHeader_returns400() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Mashal", stationId, "60.0", "200.0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    // The header is checked before the body: @CurrentUser is the first controller parameter.
    @Test
    void settings_missingHeaderAndInvalidBody_returnsMissingDeviceIdFirst() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("M", stationId, "0", "200.0")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @Test
    void settings_textPlainBody_returns415() throws Exception {
        mvc.perform(put("/api/v1/users/me/settings")
                        .header(HEADER, DEVICE)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }
}