package com.ecopulse.user;

import com.ecopulse.common.NotFoundException;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final StationRepository stationRepository;

    public UserService(UserRepository userRepository, StationRepository stationRepository) {
        this.userRepository = userRepository;
        this.stationRepository = stationRepository;
    }

    // The user is already resolved from X-Device-Id by CurrentUserArgumentResolver.
    public UserDto getProfile(User user) {
        return UserDto.from(user);
    }

    @Transactional
    public UserDto updateSettings(User user, UpdateSettingsRequest request) {
        Station station = stationRepository.findById(request.homeStationId())
                .orElseThrow(() -> new NotFoundException("Station " + request.homeStationId() + " not found"));

        user.updateSettings(
                request.displayName(),
                station,
                request.pm25Threshold(),
                request.pm10Threshold(),
                request.waterAlertsEnabled());

        // The user arrives detached (resolved outside this transaction), so save() merges it.
        return UserDto.from(userRepository.save(user));
    }
}
