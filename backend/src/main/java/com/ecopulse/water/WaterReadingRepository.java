package com.ecopulse.water;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WaterReadingRepository extends JpaRepository<WaterReading, Long> {

    // @EntityGraph loads the station in the same query, because every DTO includes it.
    // The id is the tie-breaker when two readings share a timestamp.

    @EntityGraph(attributePaths = "station")
    Optional<WaterReading> findFirstByStationIdOrderByRecordedAtDescIdDesc(Long stationId);

    @EntityGraph(attributePaths = "station")
    List<WaterReading> findByStationIdAndRecordedAtGreaterThanEqualOrderByRecordedAtAscIdAsc(
            Long stationId, Instant since);

    boolean existsByStationId(Long stationId);
}
