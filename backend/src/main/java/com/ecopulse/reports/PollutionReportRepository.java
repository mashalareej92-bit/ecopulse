package com.ecopulse.reports;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PollutionReportRepository extends JpaRepository<PollutionReport, Long> {

    // @EntityGraph loads the reporter in the same query, because every ReportDto shows reporterName.
    // Lists are newest first; the id breaks ties. Top500 = ReportService.MAX_LIST_SIZE.

    @EntityGraph(attributePaths = "user")
    Optional<PollutionReport> findWithUserById(Long id);

    @EntityGraph(attributePaths = "user")
    List<PollutionReport> findTop500ByCreatedAtGreaterThanEqualOrderByCreatedAtDescIdDesc(Instant since);

    @EntityGraph(attributePaths = "user")
    List<PollutionReport> findTop500ByCreatedAtGreaterThanEqualAndLatitudeBetweenAndLongitudeBetweenOrderByCreatedAtDescIdDesc(
            Instant since, BigDecimal minLat, BigDecimal maxLat, BigDecimal minLon, BigDecimal maxLon);
}
