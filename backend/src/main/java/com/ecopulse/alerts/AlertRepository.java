package com.ecopulse.alerts;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    // L1, newest first. The id is the tie-breaker when two alerts share a timestamp.
    Page<Alert> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    Page<Alert> findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    // L2
    long countByUserIdAndReadFalse(Long userId);

    // L3: only ever finds the caller's own alert, so another user's id looks exactly like an unknown one.
    Optional<Alert> findByIdAndUserId(Long id, Long userId);

    // L4: one UPDATE for all of the caller's unread alerts. The persistence context is cleared so alerts loaded
    // earlier in the same transaction do not keep showing as unread.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Alert a set a.read = true where a.user.id = :userId and a.read = false")
    int markAllRead(@Param("userId") Long userId);

    // De-duplication: same user, type, severity and station, created strictly after "after".
    // The station is the one of the reading the alert points at.

    boolean existsByUserIdAndAlertTypeAndSeverityAndAirReadingStationIdAndCreatedAtAfter(
            Long userId, AlertType alertType, AlertSeverity severity, Long stationId, Instant after);

    boolean existsByUserIdAndAlertTypeAndSeverityAndWaterReadingStationIdAndCreatedAtAfter(
            Long userId, AlertType alertType, AlertSeverity severity, Long stationId, Instant after);
}
