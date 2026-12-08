package com.ecopulse.app.network.dto;

/** One item of L1 (docs/api-contract.md, Alerts). The station is named in the title. */
public class AlertDto {

    private long id;
    /** AIR or WATER. */
    private String alertType;
    /** INFO, WARNING or CRITICAL. */
    private String severity;
    private String title;
    private String message;
    private boolean read;
    /** ISO-8601 UTC. Convert to PKT for display. */
    private String createdAt;

    public long getId() { return id; }
    public String getAlertType() { return alertType; }
    public String getSeverity() { return severity; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public String getCreatedAt() { return createdAt; }
}
