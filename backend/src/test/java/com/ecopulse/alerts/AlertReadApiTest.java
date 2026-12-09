package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** L3 and L4: marking alerts as read. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // every test rolls back
class AlertReadApiTest {

    private static final String DEVICE = "cccccccc-0000-4000-8000-000000000001";
    private static final String OTHER_DEVICE = "cccccccc-0000-4000-8000-000000000002";
    private static final String HEADER = "X-Device-Id";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StationRepository stationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AirReadingRepository airRepository;
    @Autowired private AlertRepository alertRepository;

    private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private Station station;
    private User me;
    private User other;
    private Alert first;
    private Alert second;
    private Alert third;
    private Alert othersAlert;

    @BeforeEach
    void seed() {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES ('Read Api Station', 'Lahore', 'PUNJAB_PLAINS', 31.5204, 74.3587)");
        station = stationRepository.findById(jdbc.queryForObject(
                "SELECT id FROM station WHERE name = 'Read Api Station'", Long.class)).orElseThrow();
        me = userRepository.save(new User(DEVICE));
        other = userRepository.save(new User(OTHER_DEVICE));
        first = alert(me, "first", 3);
        second = alert(me, "second", 2);
        third = alert(me, "third", 1);
        othersAlert = alert(other, "theirs", 1);
    }

    private Alert alert(User owner, String title, int hoursAgo) {
        AirReading reading = airRepository.save(new AirReading(station, new BigDecimal("60.0"),
                new BigDecimal("100.0"), AirQualityCategory.UNHEALTHY, "SIMULATED",
                now.minus(Duration.ofHours(hoursAgo))));
        return alertRepository.save(Alert.air(owner, AlertSeverity.WARNING, title, "message", reading));
    }

    private void unreadCountIs(String device, int expected) throws Exception {
        mvc.perform(get("/api/v1/alerts/unread-count").header(HEADER, device))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(expected));
    }

    private boolean isRead(Alert alert) {
        return jdbc.queryForObject("SELECT is_read FROM alert WHERE id = ?", Boolean.class, alert.getId());
    }

    // ---------- L3 ----------

    @Test
    void markOne_returns204_marksOnlyThatAlert_andTheUnreadCountDrops() throws Exception {
        unreadCountIs(DEVICE, 3);

        mvc.perform(patch("/api/v1/alerts/{id}/read", second.getId()).header(HEADER, DEVICE))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        alertRepository.flush();
        assertEquals(true, isRead(second));
        assertEquals(false, isRead(first));
        assertEquals(false, isRead(third));
        unreadCountIs(DEVICE, 2);
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE))
                .andExpect(jsonPath("$.items[?(@.title == 'second')].read").value(true))
                .andExpect(jsonPath("$.items[?(@.title == 'third')].read").value(false));
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param("unreadOnly", "true"))
                .andExpect(jsonPath("$.totalItems").value(2));
    }

    @Test
    void markOne_isIdempotent() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(patch("/api/v1/alerts/{id}/read", first.getId()).header(HEADER, DEVICE))
                    .andExpect(status().isNoContent());
        }

        unreadCountIs(DEVICE, 2);
    }

    @Test
    void markOne_anotherUsersAlert_isNotFound_andStaysUnread() throws Exception {
        mvc.perform(patch("/api/v1/alerts/{id}/read", othersAlert.getId()).header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        alertRepository.flush();
        assertEquals(false, isRead(othersAlert));
        unreadCountIs(OTHER_DEVICE, 1);
        unreadCountIs(DEVICE, 3);
    }

    @Test
    void markOne_unknownId_isNotFound_withTheSameAnswerAsSomeoneElsesAlert() throws Exception {
        String unknown = mvc.perform(patch("/api/v1/alerts/{id}/read", 999_999).header(HEADER, DEVICE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andReturn().getResponse().getContentAsString();
        String foreign = mvc.perform(patch("/api/v1/alerts/{id}/read", othersAlert.getId()).header(HEADER, DEVICE))
                .andReturn().getResponse().getContentAsString();

        // Same shape and wording apart from the id and timestamp: nothing says the other alert exists.
        assertEquals(unknown.replaceAll("\\d+", "#"), foreign.replaceAll("\\d+", "#"));
    }

    @Test
    void markOne_idThatIsNotANumber_returns400() throws Exception {
        mvc.perform(patch("/api/v1/alerts/abc/read").header(HEADER, DEVICE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    // ---------- L4 ----------

    @Test
    void markAll_returns204_marksEveryOfMyAlerts_butNotSomeoneElses() throws Exception {
        mvc.perform(patch("/api/v1/alerts/read-all").header(HEADER, DEVICE))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        alertRepository.flush();
        assertEquals(true, isRead(first) && isRead(second) && isRead(third));
        assertEquals(false, isRead(othersAlert));
        unreadCountIs(DEVICE, 0);
        unreadCountIs(OTHER_DEVICE, 1);
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE).param("unreadOnly", "true"))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/v1/alerts").header(HEADER, DEVICE))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void markAll_isIdempotent_andFineWithNothingToMark() throws Exception {
        mvc.perform(patch("/api/v1/alerts/read-all").header(HEADER, DEVICE)).andExpect(status().isNoContent());
        mvc.perform(patch("/api/v1/alerts/read-all").header(HEADER, DEVICE)).andExpect(status().isNoContent());
        // A user who has never had an alert.
        mvc.perform(patch("/api/v1/alerts/read-all").header(HEADER, "cccccccc-0000-4000-8000-000000000003"))
                .andExpect(status().isNoContent());

        unreadCountIs(DEVICE, 0);
    }

    @Test
    void markAll_thenANewAlert_isUnread() throws Exception {
        mvc.perform(patch("/api/v1/alerts/read-all").header(HEADER, DEVICE)).andExpect(status().isNoContent());
        alert(me, "fresh", 0);

        unreadCountIs(DEVICE, 1);
    }

    // ---------- device id ----------

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/alerts/1/read", "/api/v1/alerts/read-all"})
    void missingDeviceId_returns400(String url) throws Exception {
        mvc.perform(patch(url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("MISSING_DEVICE_ID"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/alerts/1/read", "/api/v1/alerts/read-all"})
    void invalidDeviceId_returns400(String url) throws Exception {
        mvc.perform(patch(url).header(HEADER, "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_DEVICE_ID"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/alerts/1/read", "/api/v1/alerts/read-all"})
    void otherMethods_areNotAllowed(String url) throws Exception {
        mvc.perform(get(url).header(HEADER, DEVICE))
                .andExpect(status().isMethodNotAllowed());
    }
}
