package com.ecopulse.reports;

import com.ecopulse.user.User;

import java.math.BigDecimal;
import java.time.Instant;

/** ReportDto from docs/api-contract.md. The photo itself is fetched separately with M4. */
public record ReportDto(
        Long id,
        ReportCategory category,
        String description,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean hasPhoto,
        String reporterName,
        Instant createdAt) {

    public static final String ANONYMOUS = "Anonymous";

    /** The reporter (r.getUser()) must already be loaded. */
    public static ReportDto from(PollutionReport r) {
        return new ReportDto(r.getId(), r.getCategory(), r.getDescription(), r.getLatitude(), r.getLongitude(),
                r.getPhotoPath() != null, reporterName(r.getUser()), r.getCreatedAt());
    }

    private static String reporterName(User user) {
        String name = user.getDisplayName();
        return (name == null || name.isBlank()) ? ANONYMOUS : name;
    }
}
