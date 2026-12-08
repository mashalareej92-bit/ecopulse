package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** L1 and L2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class AlertApiTest {

    private static final String DEVICE = "bbbbbbbb-0000-4000-8000-000000000001";
    private static final String OTHER_DEVICE = "bbbbbbbb-0000-4000-8000-000000000002";
    private static final String HEADER = "X-Device-Id";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private StationRepository stationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AirReadingRepository airRepository;
    @Autowired private AlertRepository alertRepository;

    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private Station station;
    private User user;

    @BeforeEach
    void seed() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Alert Api Station', 'Lahore', 'PUNJAB_PLAINS', 31.5204, 74.3587)");
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = 'Alert Api Station'", Long.class);
        station = stationRepository.findById(id).orElseThrow();
        user = userRepository.save(new User(DEVICE));
    }

    private Alert alert(User owner, String title, Duration ago) {
        AirReading reading = airRepository.save(new AirReading(station, new BigDecimal("60.0"),
                new BigDecimal("100.0"), AirQualityCategory.UNHEALTHY, "SIMULATED", now.minus(ago)));
        return alertRepository.save(Alert.air(owner, AlertSeverity.WARNING, title, "message of " + title, reading));
    }

    // ---------- L1 ----------

    @Test
    void list_returnsMyAlertsNewestFirst_inContractShape() throws Exception {
        alert(user, "older", Duration.ofHours(2));
        Alert newer = alert(user, "newer", Duration.ofMinutes(5));
        alert(userRepository.save(new User(OTHER_DEVICE)), "someone else's", Duration.ofMinutes(1));

        String json = mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].id").value(newer.getId()))
                .andExpect(jsonPath("$.items[0].alertType").value("AIR"))
                .andExpect(jsonPath("$.items[0].severity").value("WARNING"))
                .andExpect(jsonPath("$.items[0].title").value("newer"))
                .andExpect(jsonPath("$.items[0].message").value("message of newer"))
                .andExpect(jsonPath("$.items[0].read").value(false))
                .andExpect(jsonPath("$.items[0].createdAt").value(newer.getCreatedAt().toString()))
                .andExpect(jsonPath("$.items[1].title").value("older"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andReturn().getResponse().getContentAsString();

        Set<String> fields = new HashSet<>();
        objectMapper.readTree(json).get("items").get(0).fieldNames().forEachRemaining(fields::add);
        assertEquals(Set.of("id", "alertType", "severity", "title", "message", "read", "createdAt"), fields);
    }

    @Test
    void list_pagesAndFiltersUnread() throws Exception {
        alert(user, "third", Duration.ofHours(3));
        alert(user, "second", Duration.ofHours(2));
        Alert first = alert(user, "first", Duration.ofHours(1));
        alertRepository.flush();
        jdbc.update("UPDATE alert SET is_read = TRUE WHERE id = ?", first.getId());

        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("third"))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param("unreadOnly", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].title").value("second"));
    }

    @Test
    void list_noAlerts_isAnEmptyPage() throws Exception {
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource({"page,-1", "size,0", "size,101", "page,abc", "unreadOnly,maybe"})
    void list_badParameter_returns400(String name, String value) throws Exception {
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "100"})
    void list_sizeLimitsAreAllowed(String size) throws Exception {
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param("size", size))
                .andExpect(status().isOk());
    }

    // ---------- L2 ----------

    @Test
    void unreadCount_countsOnlyMyUnreadAlerts() throws Exception {
        alert(user, "one", Duration.ofHours(2));
        Alert read = alert(user, "two", Duration.ofHours(1));
        alert(userRepository.save(new User(OTHER_DEVICE)), "other", Duration.ofMinutes(1));
        alertRepository.flush();
        jdbc.update("UPDATE alert SET is_read = TRUE WHERE id = ?", read.getId());

        mvc.perform(get("/api/v1/alerts/unread-count").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void unreadCount_noAlerts_isZero() throws Exception {
        mvc.perform(get("/api/v1/alerts/unread-count").header(HEADER, DEVICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    // ---------- device id ----------

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/alerts", "/api/v1/alerts?size=0", "/api/v1/alerts/unread-count"})
    void missingDeviceId_returns400(String url) throws Exception {
        mvc.perform(get(url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/alerts", "/api/v1/alerts/unread-count"})
    void invalidDeviceId_returns400(String url) throws Exception {
        mvc.perform(get(url).header(HEADER, "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DEVICE_ID"));
    }
}
