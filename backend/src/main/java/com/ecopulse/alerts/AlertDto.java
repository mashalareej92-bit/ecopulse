package com.ecopulse.alerts;

import java.time.Instant;

/** One item of L1 (docs/api-contract.md, Alerts). */
public record AlertDto(
        Long id,
        AlertType alertType,
        AlertSeverity severity,
        String title,
        String message,
        boolean read,
        Instant createdAt) {

    public static AlertDto from(Alert a) {
        return new AlertDto(a.getId(), a.getAlertType(), a.getSeverity(), a.getTitle(), a.getMessage(),
                a.isRead(), a.getCreatedAt());
    }
}
