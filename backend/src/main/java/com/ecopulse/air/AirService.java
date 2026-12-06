package com.ecopulse.air;

import com.ecopulse.common.NotFoundException;
import com.ecopulse.common.ValidationFailedException;
import com.ecopulse.station.Station;
import com.ecopulse.station.StationRepository;
import com.ecopulse.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class AirService {

    private final AirReadingRepository airReadingRepository;
    private final StationRepository stationRepository;

    public AirService(AirReadingRepository airReadingRepository, StationRepository stationRepository) {
        this.airReadingRepository = airReadingRepository;
        this.stationRepository = stationRepository;
    }

    /** Q1: newest reading of the given station, or of the user's home station. */
    @Transactional(readOnly = true)
    public AirReadingDto getLatest(User user, Long stationId) {
        Station station = resolveStation(user, stationId);
        return airReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(station.getId())
                .map(AirReadingDto::from)
                .orElseThrow(() -> new NotFoundException("No air readings yet for station " + station.getId()));
    }

    /** Q2: readings of the last {@code hours} hours, oldest first. An empty list is a valid answer. */
    @Transactional(readOnly = true)
    public List<AirReadingDto> getHistory(User user, Long stationId, int hours) {
        Station station = resolveStation(user, stationId);
        Instant since = Instant.now().minus(Duration.ofHours(hours));
        return airReadingRepository
                .findByStationIdAndRecordedAtGreaterThanEqualOrderByRecordedAtAscIdAsc(station.getId(), since)
                .stream()
                .map(AirReadingDto::from)
                .toList();
    }

    /** stationId if given (404 if unknown), else the home station (400 if none is set). */
    private Station resolveStation(User user, Long stationId) {
        if (stationId != null) {
            return stationRepository.findById(stationId)
                    .orElseThrow(() -> new NotFoundException("Station " + stationId + " not found"));
        }
        if (user.getHomeStation() == null) {
            throw new ValidationFailedException("No stationId given and no home station set",
                    "stationId", "is required when no home station is set");
        }
        return user.getHomeStation();
    }
}
