package com.capsule.returnrefund.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * MongoDB document for timeline/audit events on each return.
 *
 * MySQL stores the current state, while MongoDB stores the event history.
 */
@Document(collection = "return_audit_events")
public class ReturnAuditEvent {

    @Id
    private String id;

    @Indexed
    private Long returnRequestId;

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

    public Long getReturnRequestId() {
        return returnRequestId;
    }

    public void setReturnRequestId(Long returnRequestId) {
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
