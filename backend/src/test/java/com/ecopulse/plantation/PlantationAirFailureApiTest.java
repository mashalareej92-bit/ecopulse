package com.ecopulse.plantation;

import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.rainwater.WeatherClient;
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

import java.util.Set;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** P2 must still answer when reading the air data itself goes wrong. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlantationAirFailureApiTest {

    private static final String DEVICE = "dddddddd-0000-4000-8000-0000000000cc";

    @MockitoBean private WeatherClient weatherClient;
    @MockitoBean private AirReadingRepository airReadingRepository;

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SpeciesRepository speciesRepository;

    @Test
    void airReadingTrouble_neverFailsP2() throws Exception {
        speciesRepository.save(new Species("Neem", "نیم", "Azadirachta indica", "About Neem", WaterNeed.LOW,
                "https://example.org/neem", Set.of(new Suitability(Region.SINDH, Season.SPRING))));
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) VALUES "
                + "('Air Failure Test', 'Test', 'SINDH', 24.5, 67.5)");
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = 'Air Failure Test'", Long.class);
        mvc.perform(put("/api/v1/users/me/settings").header("X-Device-Id", DEVICE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"homeStationId\":" + id + ",\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,"
                        + "\"waterAlertsEnabled\":true}")).andExpect(status().isOk());
        when(airReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(anyLong()))
                .thenThrow(new IllegalStateException("database trouble"));

        mvc.perform(get("/api/v1/plantation/recommendations").header("X-Device-Id", DEVICE)
                        .param("region", "SINDH").param("season", "SPRING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.species.length()").value(1))
                .andExpect(jsonPath("$.feasibility.airQualityUsed").value(false));
    }
}
