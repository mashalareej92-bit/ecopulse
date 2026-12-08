package com.ecopulse.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByDeviceId(String deviceId);

    /** Who gets alerts for a station (docs/thresholds.md). */
    List<User> findByHomeStationId(Long stationId);
}