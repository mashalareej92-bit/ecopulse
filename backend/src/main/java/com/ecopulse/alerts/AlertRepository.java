package com.ecopulse.alerts;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    // L1, newest first. The id is the tie-breaker when two alerts share a timestamp.
    Page<Alert> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    Page<Alert> findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    // L2
    long countByUserIdAndReadFalse(Long userId);

    // De-duplication: same user, type, severity and station, created strictly after "after".
    // The station is the one of the reading the alert points at.

    boolean existsByUserIdAndAlertTypeAndSeverityAndAirReadingStationIdAndCreatedAtAfter(
            Long userId, AlertType alertType, AlertSeverity severity, Long stationId, Instant after);

    boolean existsByUserIdAndAlertTypeAndSeverityAndWaterReadingStationIdAndCreatedAtAfter(
            Long userId, AlertType alertType, AlertSeverity severity, Long stationId, Instant after);
}
