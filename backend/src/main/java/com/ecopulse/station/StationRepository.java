package com.ecopulse.station;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StationRepository extends JpaRepository<Station, Long> {

    // Spring builds the SQL from the method name: SELECT * FROM station ORDER BY name
    List<Station> findAllByOrderByNameAsc();
}