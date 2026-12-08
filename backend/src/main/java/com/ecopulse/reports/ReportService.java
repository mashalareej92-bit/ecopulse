package com.ecopulse.reports;

import com.ecopulse.common.NotFoundException;
import com.ecopulse.common.ValidationFailedException;
import com.ecopulse.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class ReportService {

    /** M2 never returns more rows than this (the repository methods are Top500). */
    public static final int MAX_LIST_SIZE = 500;

    private final PollutionReportRepository repository;
    private final PhotoStorage photoStorage;
    private final long maxPhotoBytes;

    // Same limit as the multipart parser (application.yml), so there is one number to change.
    public ReportService(PollutionReportRepository repository, PhotoStorage photoStorage,
                         @Value("${spring.servlet.multipart.max-file-size:5MB}") DataSize maxPhotoSize) {
        this.repository = repository;
        this.photoStorage = photoStorage;
        this.maxPhotoBytes = maxPhotoSize.toBytes();
    }

    /**
     * M1. The photo is optional; an empty file part counts as no photo. The photo is written first and
     * deleted again if the database insert fails, so no row ever points at a missing file.
     */
    public ReportDto create(User user, ReportRequest request, MultipartFile photo) {
        String photoName = (photo == null || photo.isEmpty()) ? null : storePhoto(photo);

        PollutionReport report = new PollutionReport(user, ReportCategory.valueOf(request.category()),
                request.description(),
                request.latitude().setScale(6, RoundingMode.HALF_UP),
                request.longitude().setScale(6, RoundingMode.HALF_UP),
                photoName,
                // DATETIME(6) keeps microseconds: truncating here makes M1 and M3 return the same createdAt.
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        try {
            return ReportDto.from(repository.save(report));
        } catch (RuntimeException e) {
            if (photoName != null) photoStorage.delete(photoName);
            throw e;
        }
    }

    /** M2: reports of the last {@code days} days, newest first, optionally inside a lat/lon box. */
    @Transactional(readOnly = true)
    public List<ReportDto> list(int days, BigDecimal minLat, BigDecimal maxLat, BigDecimal minLon, BigDecimal maxLon) {
        Instant since = Instant.now().minus(Duration.ofDays(days));
        boolean anyBound = minLat != null || maxLat != null || minLon != null || maxLon != null;

        List<PollutionReport> reports;
        if (!anyBound) {
            reports = repository.findTop500ByCreatedAtGreaterThanEqualOrderByCreatedAtDescIdDesc(since);
        } else {
            requireBound("minLat", minLat);
            requireBound("maxLat", maxLat);
            requireBound("minLon", minLon);
            requireBound("maxLon", maxLon);
            requireOrdered("minLat", minLat, "maxLat", maxLat);
            requireOrdered("minLon", minLon, "maxLon", maxLon);
            reports = repository
                    .findTop500ByCreatedAtGreaterThanEqualAndLatitudeBetweenAndLongitudeBetweenOrderByCreatedAtDescIdDesc(
                            since, minLat, maxLat, minLon, maxLon);
        }
        return reports.stream().map(ReportDto::from).toList();
    }

    /** M3. Reports are public: any device can read any report. */
    @Transactional(readOnly = true)
    public ReportDto get(Long id) {
        return ReportDto.from(find(id));
    }

    /** M4: 404 if the report does not exist, has no photo, or its file is gone. */
    @Transactional(readOnly = true)
    public StoredPhoto getPhoto(Long id) {
        PollutionReport report = find(id);
        if (report.getPhotoPath() == null) {
            throw new NotFoundException("Report " + id + " has no photo");
        }
        return photoStorage.load(report.getPhotoPath())
                .orElseThrow(() -> new NotFoundException("Photo for report " + id + " not found"));
    }

    private PollutionReport find(Long id) {
        return repository.findWithUserById(id)
                .orElseThrow(() -> new NotFoundException("Report " + id + " not found"));
    }

    /** Checks size, then the real type from the first bytes, then stores it. */
    private String storePhoto(MultipartFile photo) {
        if (photo.getSize() > maxPhotoBytes) {
            // Normally the multipart parser stops this first; mapped to 413 FILE_TOO_LARGE either way.
            throw new MaxUploadSizeExceededException(maxPhotoBytes);
        }
        byte[] bytes;
        try {
            bytes = photo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read uploaded photo", e);
        }
        PhotoType type = PhotoType.detect(bytes).orElseThrow(UnsupportedFileTypeException::new);
        return photoStorage.save(bytes, type.extension());
    }

    private static void requireBound(String name, BigDecimal value) {
        if (value == null) {
            throw new ValidationFailedException("All four bounds are required when any bound is given",
                    name, "is required when any bound is given");
        }
    }

    private static void requireOrdered(String minName, BigDecimal min, String maxName, BigDecimal max) {
        if (min.compareTo(max) > 0) {
            throw new ValidationFailedException(minName + " must not be greater than " + maxName,
                    minName, "must be less than or equal to " + maxName);
        }
    }
}
