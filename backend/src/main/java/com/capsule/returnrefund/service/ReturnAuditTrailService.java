package com.capsule.returnrefund.service;

import com.capsule.returnrefund.model.ReturnAuditEvent;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnAuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Handles writing and reading return audit events in MongoDB.
 *
 * If MongoDB is not configured or unavailable, the app still works and this
 * service degrades gracefully by logging a warning.
 */
@Service
public class ReturnAuditTrailService {

    private static final Logger log = LoggerFactory.getLogger(ReturnAuditTrailService.class);

    private final Optional<ReturnAuditEventRepository> auditRepository;

    public ReturnAuditTrailService(Optional<ReturnAuditEventRepository> auditRepository) {
        this.auditRepository = auditRepository;
    }

    public void logCreated(ReturnRequest request) {
        writeEvent(request, "RETURN_CREATED", request.getStage(), "customer", "Return request created");
    }

    public void logStatusUpdated(ReturnRequest request, ReturnStage previousStage, ReturnStage newStage) {
        String details = "Status changed from " + previousStage + " to " + newStage;
        writeEvent(request, "STATUS_UPDATED", newStage, "system", details);
    }

    public void logDeleted(ReturnRequest request) {
        writeEvent(request, "RETURN_DELETED", request.getStage(), "system", "Return request deleted");
    }

    public List<ReturnAuditEvent> getEvents(String returnRequestId) {
        if (auditRepository.isEmpty()) {
            return Collections.emptyList();
        }

        try {
            return auditRepository.get().findByReturnRequestIdOrderByOccurredAtDesc(returnRequestId);
        } catch (DataAccessException ex) {
            log.warn("Could not read audit events from MongoDB for return {}: {}", returnRequestId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private void writeEvent(ReturnRequest request,
                            String eventType,
                            ReturnStage stage,
                            String actor,
                            String details) {
        if (auditRepository.isEmpty()) {
            return;
        }

        ReturnAuditEvent event = new ReturnAuditEvent();
        event.setReturnRequestId(request.getId());
        event.setEventType(eventType);
        event.setStage(stage);
        event.setActor(actor);
        event.setDetails(details);
        event.setOccurredAt(LocalDateTime.now());

        try {
            auditRepository.get().save(event);
        } catch (DataAccessException ex) {
            log.warn("Could not write audit event to MongoDB for return {}: {}", request.getId(), ex.getMessage());
        }
    }
}
