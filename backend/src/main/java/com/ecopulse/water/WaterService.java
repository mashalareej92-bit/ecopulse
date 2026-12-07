package com.ecopulse.water;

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
public class WaterService {

    private final WaterReadingRepository waterReadingRepository;
    private final StationRepository stationRepository;
    private final WaterQualityClassifier classifier;

    public WaterService(WaterReadingRepository waterReadingRepository, StationRepository stationRepository,
                        WaterQualityClassifier classifier) {
        this.waterReadingRepository = waterReadingRepository;
        this.stationRepository = stationRepository;
        this.classifier = classifier;
    }

    /** W1: newest reading of the given station, or of the user's home station. */
    @Transactional(readOnly = true)
    public WaterReadingDto getLatest(User user, Long stationId) {
        Station station = resolveStation(user, stationId);
        return waterReadingRepository.findFirstByStationIdOrderByRecordedAtDescIdDesc(station.getId())
                .map(this::toDto)
                .orElseThrow(() -> new NotFoundException("No water readings yet for station " + station.getId()));
    }

    /** W2: readings of the last {@code hours} hours, oldest first. An empty list is a valid answer. */
    @Transactional(readOnly = true)
    public List<WaterReadingDto> getHistory(User user, Long stationId, int hours) {
        Station station = resolveStation(user, stationId);
        Instant since = Instant.now().minus(Duration.ofHours(hours));
        return waterReadingRepository
                .findByStationIdAndRecordedAtGreaterThanEqualOrderByRecordedAtAscIdAsc(station.getId(), since)
                .stream()
                .map(this::toDto)
                .toList();
    }

    // Flags are not stored; they are derived from the stored values with the same classifier that set the status.
    private WaterReadingDto toDto(WaterReading reading) {
        return WaterReadingDto.from(reading, classifier.flags(reading));
    }

    /** stationId if given (404 if unknown), else the home station (400 if none is set). Same rules as Air. */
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
