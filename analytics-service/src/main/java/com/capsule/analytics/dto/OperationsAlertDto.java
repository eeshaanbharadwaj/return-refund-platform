package com.capsule.analytics.dto;

public class OperationsAlertDto {

    private String id;
    private String severity;
    private String title;
    private String message;
    private String slaTarget;

    public OperationsAlertDto() {
    }

    public OperationsAlertDto(String id, String severity, String title, String message, String slaTarget) {
        this.id = id;
        this.severity = severity;
        this.title = title;
        this.message = message;
        this.slaTarget = slaTarget;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSlaTarget() {
        return slaTarget;
    }

    public void setSlaTarget(String slaTarget) {
        this.slaTarget = slaTarget;
    }
}
