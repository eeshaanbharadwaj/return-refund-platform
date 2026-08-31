package com.capsule.audit.dto;

import com.capsule.audit.model.ActionType;
import com.capsule.audit.model.AuditLogEntry;

import java.time.LocalDateTime;
import java.util.Map;

public class AuditLogResponse {

    private String id;
    private String returnRequestId;
    private ActionType action;
    private String actor;
    private String previousState;
    private String newState;
    private String details;
    private Map<String, Object> metadata;
    private LocalDateTime timestamp;

    public static AuditLogResponse fromEntity(AuditLogEntry entry) {
        AuditLogResponse res = new AuditLogResponse();
        res.setId(entry.getId());
        res.setReturnRequestId(entry.getReturnRequestId());
        res.setAction(entry.getAction());
        res.setActor(entry.getActor());
        res.setPreviousState(entry.getPreviousState());
        res.setNewState(entry.getNewState());
        res.setDetails(entry.getDetails());
        res.setMetadata(entry.getMetadata());
        res.setTimestamp(entry.getTimestamp());
        return res;
    }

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

    public ActionType getAction() {
        return action;
    }

    public void setAction(ActionType action) {
        this.action = action;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public String getPreviousState() {
        return previousState;
    }

    public void setPreviousState(String previousState) {
        this.previousState = previousState;
    }

    public String getNewState() {
        return newState;
    }

    public void setNewState(String newState) {
        this.newState = newState;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}
