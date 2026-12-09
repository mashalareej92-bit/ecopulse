package com.ecopulse.alerts;

import com.ecopulse.air.AirReading;
import com.ecopulse.air.AirReadingRepository;
import com.ecopulse.common.NotFoundException;
import com.ecopulse.common.PageResponse;
import com.ecopulse.user.User;
import com.ecopulse.user.UserRepository;
import com.ecopulse.water.WaterQualityClassifier;
import com.ecopulse.water.WaterReading;
import com.ecopulse.water.WaterReadingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Creates alerts from new readings (docs/thresholds.md) and serves L1 and L2.
 * Only users whose home station is the reading's station get an alert.
 */
@Service
public class AlertService {

    /** At most one alert per user, station, type and severity in this window. Exactly 30 minutes later is allowed. */
    static final Duration DEDUP_WINDOW = Duration.ofMinutes(30);

    private final AlertRepository alertRepository;
    private final UserRepository userRepository;
    private final AirReadingRepository airReadingRepository;
    private final WaterReadingRepository waterReadingRepository;
    private final WaterQualityClassifier waterClassifier;

    public AlertService(AlertRepository alertRepository, UserRepository userRepository,
                        AirReadingRepository airReadingRepository, WaterReadingRepository waterReadingRepository,
                        WaterQualityClassifier waterClassifier) {
        this.alertRepository = alertRepository;
        this.userRepository = userRepository;
        this.airReadingRepository = airReadingRepository;
        this.waterReadingRepository = waterReadingRepository;
        this.waterClassifier = waterClassifier;
    }

    /**
     * Called after the simulators have saved a station's live readings: evaluates the newest air and water
     * reading, but only if it was recorded at or after {@code since}. So if a simulator failed this round,
     * its older reading is not alerted on again.
     */
    @Transactional
    public void evaluateStation(Long stationId, Instant since) {
        airReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(stationId)
                .filter(r -> !r.getRecordedAt().isBefore(since))
                .ifPresent(this::evaluate);
        waterReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(stationId)
                .filter(r -> !r.getRecordedAt().isBefore(since))
                .ifPresent(this::evaluate);
    }

    /** Creates the AIR alerts a saved reading is due. */
    @Transactional
    public void evaluate(AirReading reading) {
        Long stationId = reading.getStation().getId();
        Instant after = reading.getRecordedAt().minus(DEDUP_WINDOW);
        for (User user : userRepository.findByHomeStationId(stationId)) {
            AlertRules.airSeverity(reading.getPm25(), reading.getPm10(), reading.getCategory(),
                            user.getPm25Threshold(), user.getPm10Threshold())
                    .filter(severity -> !alertRepository
                            .existsByUserIdAndAlertTypeAndSeverityAndAirReadingStationIdAndCreatedAtAfter(
                                    user.getId(), AlertType.AIR, severity, stationId, after))
                    .ifPresent(severity -> alertRepository.save(Alert.air(user, severity,
                            AlertText.airTitle(reading),
                            AlertText.airMessage(reading, user.getPm25Threshold(), user.getPm10Threshold()),
                            reading)));
        }
    }

    /** Creates the WATER alerts a saved reading is due, for users with water alerts switched on. */
    @Transactional
    public void evaluate(WaterReading reading) {
        AlertRules.waterSeverity(reading.getStatus()).ifPresent(severity -> {
            Long stationId = reading.getStation().getId();
            Instant after = reading.getRecordedAt().minus(DEDUP_WINDOW);
            for (User user : userRepository.findByHomeStationId(stationId)) {
                if (!user.isWaterAlertsEnabled() || alertRepository
                        .existsByUserIdAndAlertTypeAndSeverityAndWaterReadingStationIdAndCreatedAtAfter(
                                user.getId(), AlertType.WATER, severity, stationId, after)) {
                    continue;
                }
                alertRepository.save(Alert.water(user, severity,
                        AlertText.waterTitle(reading.getStation().getName(), reading.getStatus()),
                        AlertText.waterMessage(waterClassifier.flags(reading)),
                        reading));
            }
        });
    }

    /** L1: this user's alerts, newest first. */
    @Transactional(readOnly = true)
    public PageResponse<AlertDto> getAlerts(User user, boolean unreadOnly, int page, int size) {
        PageRequest request = PageRequest.of(page, size);
        Page<Alert> alerts = unreadOnly
                ? alertRepository.findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(user.getId(), request)
                : alertRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId(), request);
        return PageResponse.from(alerts, AlertDto::from);
    }

    /** L3. The alert must be this user's; otherwise it is reported as not found. Repeating it changes nothing. */
    @Transactional
    public void markRead(User user, Long alertId) {
        Alert alert = alertRepository.findByIdAndUserId(alertId, user.getId())
                .orElseThrow(() -> new NotFoundException("Alert " + alertId + " not found"));
        alert.markRead();
    }

    /** L4. */
    @Transactional
    public void markAllRead(User user) {
        alertRepository.markAllRead(user.getId());
    }

    /** L2. */
    @Transactional(readOnly = true)
    public UnreadCountDto getUnreadCount(User user) {
        return new UnreadCountDto(alertRepository.countByUserIdAndReadFalse(user.getId()));
    }
}
