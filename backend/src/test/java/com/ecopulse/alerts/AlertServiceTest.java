package com.ecopulse.alerts;

import com.ecopulse.air.AirQualityCategory;
import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import com.ecopulse.water.WaterLevel;
import com.ecopulse.water.WaterReading;
import com.ecopulse.water.WaterReadingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which alerts are created and de-duplicated, against the real queries (H2). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional // every test rolls back
class AlertServiceTest {

    @Autowired private AlertService service;
    @Autowired private AlertRepository alertRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private StationRepository stationRepository;
    @Autowired private AirReadingRepository airRepository;
    @Autowired private WaterReadingRepository waterRepository;
    @Autowired private JdbcTemplate jdbc;

    private final Instant start = Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(Duration.ofHours(3));
    private Station lahore;
    private Station karachi;
    private User user;

    @BeforeEach
    void seed() {
        lahore = station("Alert Lahore");
        karachi = station("Alert Karachi");
        user = user("aaaaaaaa-0000-4000-8000-000000000001", lahore, "55.5", true);
    }

    private Station station(String name) {
        jdbc.update("INSERT INTO station (name, city, region, latitude, longitude) "
                + "VALUES (?, 'Lahore', 'PUNJAB_PLAINS', 31.5204, 74.3587)", name);
        Long id = jdbc.queryForObject("SELECT id FROM station WHERE name = ?", Long.class, name);
        return stationRepository.findById(id).orElseThrow();
    }

    private User user(String deviceId, Station home, String pm25Threshold, boolean waterAlerts) {
        User u = new User(deviceId);
        u.updateSettings(null, home, new BigDecimal(pm25Threshold), new BigDecimal("255.0"), waterAlerts);
        return userRepository.save(u);
    }

    private AirReading air(Station station, String pm25, AirQualityCategory category, Duration after) {
        return airRepository.save(new AirReading(station, new BigDecimal(pm25), new BigDecimal("100.0"),
                category, "SIMULATED", start.plus(after)));
    }

    private AirReading unhealthy(Station station, Duration after) {
        return air(station, "60.0", AirQualityCategory.UNHEALTHY, after);
    }

    private WaterReading water(Station station, String ph, WaterLevel status, Duration after) {
        return waterRepository.save(new WaterReading(station, new BigDecimal(ph), new BigDecimal("300.0"),
                new BigDecimal("2.0"), status, "SIMULATED", start.plus(after)));
    }

    private List<Alert> alerts() {
        return alertRepository.findAll().stream().sorted(Comparator.comparing(Alert::getId)).toList();
    }

    @Test
    void airAlert_hasTypeSeverityStationInTitle_andTheReadingTime() {
        AirReading reading = unhealthy(lahore, Duration.ZERO);

        service.evaluate(reading);

        Alert alert = alerts().get(0);
        assertEquals(AlertType.AIR, alert.getAlertType());
        assertEquals(AlertSeverity.WARNING, alert.getSeverity());
        assertEquals("Air quality at Alert Lahore: Unhealthy", alert.getTitle());
        assertTrue(alert.getMessage().startsWith("PM2.5 60.0 µg/m³, PM10 100.0 µg/m³"), alert.getMessage());
        assertFalse(alert.isRead());
        assertEquals(reading.getRecordedAt(), alert.getCreatedAt());
    }

    @Test
    void goodReadingUnderThresholds_andNormalWater_createNothing() {
        service.evaluate(air(lahore, "8.0", AirQualityCategory.GOOD, Duration.ZERO));
        service.evaluate(water(lahore, "7.2", WaterLevel.NORMAL, Duration.ZERO));

        assertEquals(0, alerts().size());
    }

    @Test
    void onlyUsersWithThatHomeStation_areAlerted() {
        user("aaaaaaaa-0000-4000-8000-000000000002", karachi, "55.5", true);
        user("aaaaaaaa-0000-4000-8000-000000000003", null, "55.5", true);

        service.evaluate(unhealthy(lahore, Duration.ZERO));

        assertEquals(1, alerts().size());
    }

    @Test
    void eachUsersOwnThresholdIsUsed() {
        user("aaaaaaaa-0000-4000-8000-000000000002", lahore, "100.0", true);

        service.evaluate(unhealthy(lahore, Duration.ZERO));

        assertEquals(1, alerts().size(), "60.0 is under the second user's threshold of 100.0");
    }

    @Test
    void sameSeverityWithin30Minutes_isNotRepeated() {
        service.evaluate(unhealthy(lahore, Duration.ZERO));
        service.evaluate(unhealthy(lahore, Duration.ofMinutes(2)));
        service.evaluate(unhealthy(lahore, Duration.ofMinutes(30).minusSeconds(1)));

        assertEquals(1, alerts().size());
    }

    @Test
    void exactly30MinutesLater_aNewAlertIsCreated() {
        service.evaluate(unhealthy(lahore, Duration.ZERO));
        service.evaluate(unhealthy(lahore, Duration.ofMinutes(30)));

        assertEquals(2, alerts().size());
    }

    @Test
    void differentSeverity_isNotADuplicate() {
        service.evaluate(unhealthy(lahore, Duration.ZERO));
        service.evaluate(air(lahore, "130.0", AirQualityCategory.VERY_UNHEALTHY, Duration.ofMinutes(2)));
        service.evaluate(unhealthy(lahore, Duration.ofMinutes(4)));

        assertEquals(List.of(AlertSeverity.WARNING, AlertSeverity.CRITICAL),
                alerts().stream().map(Alert::getSeverity).toList());
    }

    @Test
    void anotherStation_isNotADuplicate() {
        service.evaluate(unhealthy(lahore, Duration.ZERO));
        user.updateSettings(null, karachi, new BigDecimal("55.5"), new BigDecimal("255.0"), true);
        userRepository.save(user);

        service.evaluate(unhealthy(karachi, Duration.ofMinutes(2)));

        assertEquals(2, alerts().size());
    }

    @Test
    void airAndWater_areDeduplicatedSeparately() {
        service.evaluate(unhealthy(lahore, Duration.ZERO));                         // AIR WARNING
        service.evaluate(water(lahore, "8.7", WaterLevel.CAUTION, Duration.ZERO)); // WATER WARNING
        service.evaluate(water(lahore, "8.8", WaterLevel.CAUTION, Duration.ofMinutes(29)));
        service.evaluate(water(lahore, "8.8", WaterLevel.CAUTION, Duration.ofMinutes(30)));

        assertEquals(List.of(AlertType.AIR, AlertType.WATER, AlertType.WATER),
                alerts().stream().map(Alert::getAlertType).toList());
    }

    @Test
    void waterAlert_namesTheStationAndTheBadParameterOnly() {
        service.evaluate(water(lahore, "9.4", WaterLevel.NEEDS_FURTHER_TESTING, Duration.ZERO));

        Alert alert = alerts().get(0);
        assertEquals(AlertSeverity.CRITICAL, alert.getSeverity());
        assertEquals("Water quality at Alert Lahore: Needs further testing", alert.getTitle());
        assertTrue(alert.getMessage().startsWith("pH 9.4: "), alert.getMessage());
        assertFalse(alert.getMessage().contains("TDS"), alert.getMessage());
        assertTrue(alert.getMessage().endsWith("not a laboratory test."), alert.getMessage());
    }

    @Test
    void waterAlertsSwitchedOff_createNothing() {
        user.updateSettings(null, lahore, new BigDecimal("55.5"), new BigDecimal("255.0"), false);
        userRepository.save(user);

        service.evaluate(water(lahore, "9.4", WaterLevel.NEEDS_FURTHER_TESTING, Duration.ZERO));

        assertEquals(0, alerts().size());
    }

    @Test
    void evaluateStation_checksTheNewestReadings_butNotOlderThanTheTick() {
        unhealthy(lahore, Duration.ZERO);
        water(lahore, "8.7", WaterLevel.CAUTION, Duration.ofMinutes(10));

        service.evaluateStation(lahore.getId(), start.plus(Duration.ofMinutes(10)));

        // The air reading is older than the tick, so only water alerts.
        assertEquals(List.of(AlertType.WATER), alerts().stream().map(Alert::getAlertType).toList());
    }
}
