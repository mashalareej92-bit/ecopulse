package com.ecopulse.user;

import com.ecopulse.common.NotFoundException;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final CurrentUserResolver currentUserResolver;
    private final UserRepository userRepository;
    private final StationRepository stationRepository;

    public UserService(CurrentUserResolver currentUserResolver,
                       UserRepository userRepository,
                       StationRepository stationRepository) {
        this.currentUserResolver = currentUserResolver;
        this.userRepository = userRepository;
        this.stationRepository = stationRepository;
    }

    @Transactional
    public UserDto getProfile(String deviceId) {
        return UserDto.from(currentUserResolver.resolve(deviceId));
    }

    @Transactional
    public UserDto updateSettings(String deviceId, UpdateSettingsRequest request) {
        User user = currentUserResolver.resolve(deviceId);

        Station station = stationRepository.findById(request.homeStationId())
                .orElseThrow(() -> new NotFoundException("Station " + request.homeStationId() + " not found"));

        user.updateSettings(
                request.displayName(),
                station,
                request.pm25Threshold(),
                request.pm10Threshold(),
                request.waterAlertsEnabled());

        return UserDto.from(userRepository.save(user));
    }
}