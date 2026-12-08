package com.ecopulse.air;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AirReadingRepository extends JpaRepository<AirReading, Long> {

    // @EntityGraph loads the station in the same query, because every DTO includes it.
    // The id is the tie-breaker when two readings share a timestamp.

    @EntityGraph(attributePaths = "station")
    Optional<AirReading> findFirstByStationIdOrderByRecordedAtDescIdDesc(Long stationId);

    @EntityGraph(attributePaths = "station")
    List<AirReading> findByStationIdAndRecordedAtGreaterThanEqualOrderByRecordedAtAscIdAsc(
            Long stationId, Instant since);

    boolean existsByStationId(Long stationId);

    // Has this live observation been stored already?
    boolean existsByStationIdAndSourceAndRecordedAt(Long stationId, String source, Instant recordedAt);
}
