package com.capsule.audit.dto;

import java.util.Map;

public class AuditSummaryResponse {

    private long totalEvents;
    private Map<String, Long> eventsByAction;
    private Map<String, Long> eventsByActor;
    private long uniqueReturnsTracked;

    public long getTotalEvents() {
        return totalEvents;
    }

    public void setTotalEvents(long totalEvents) {
        this.totalEvents = totalEvents;
    }

    public Map<String, Long> getEventsByAction() {
        return eventsByAction;
    }

    public void setEventsByAction(Map<String, Long> eventsByAction) {
        this.eventsByAction = eventsByAction;
    }

    public Map<String, Long> getEventsByActor() {
        return eventsByActor;
    }

    public void setEventsByActor(Map<String, Long> eventsByActor) {
        this.eventsByActor = eventsByActor;
    }

    public long getUniqueReturnsTracked() {
        return uniqueReturnsTracked;
    }

    public void setUniqueReturnsTracked(long uniqueReturnsTracked) {
        this.uniqueReturnsTracked = uniqueReturnsTracked;
    }
}
