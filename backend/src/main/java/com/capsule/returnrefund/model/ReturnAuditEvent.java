package com.capsule.returnrefund.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * MongoDB document for timeline/audit events on each return.
 *
 * MongoDB stores both the current state and the event history for the return
 * lifecycle, so the event model references the return document ID directly.
 */
@Document(collection = "return_audit_events")
public class ReturnAuditEvent {

    @Id
    private String id;

    @Indexed
    private String returnRequestId;

    private String eventType;

    private ReturnStage stage;

    private String actor;

    private String details;

    private LocalDateTime occurredAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getReturnRequestId() {
        return returnRequestId;
    }

    public void setReturnRequestId(String returnRequestId) {
        this.returnRequestId = returnRequestId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public ReturnStage getStage() {
        return stage;
    }

    public void setStage(ReturnStage stage) {
        this.stage = stage;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }

    public void setOccurredAt(LocalDateTime occurredAt) {
        this.occurredAt = occurredAt;
    }
}
