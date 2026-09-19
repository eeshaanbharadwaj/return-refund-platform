package com.capsule.returnrefund.service;

import com.capsule.returnrefund.client.AuditServiceClient;
import com.capsule.returnrefund.model.ReturnAuditEvent;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnAuditEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Handles writing and reading return audit events in MongoDB and dispatching
 * to the centralized Audit Microservice.
 *
 * If MongoDB or the Audit Microservice is not configured or unavailable, the app still works and this
 * service degrades gracefully.
 */
@Service
public class ReturnAuditTrailService {

    private static final Logger log = LoggerFactory.getLogger(ReturnAuditTrailService.class);

    private final Optional<ReturnAuditEventRepository> auditRepository;
    private final Optional<AuditServiceClient> auditServiceClient;

    @Autowired
    public ReturnAuditTrailService(Optional<ReturnAuditEventRepository> auditRepository,
                                   Optional<AuditServiceClient> auditServiceClient) {
        this.auditRepository = auditRepository;
        this.auditServiceClient = auditServiceClient;
    }

    public ReturnAuditTrailService(Optional<ReturnAuditEventRepository> auditRepository) {
        this(auditRepository, Optional.empty());
    }

    public void logCreated(ReturnRequest request) {
        writeEvent(request, "RETURN_CREATED", null, request.getStage(), "customer", "Return request created");
    }

    public void logStatusUpdated(ReturnRequest request, ReturnStage previousStage, ReturnStage newStage) {
        String details = "Status changed from " + previousStage + " to " + newStage;
        writeEvent(request, "STATUS_UPDATED", previousStage, newStage, "system", details);
    }

    public void logInspection(ReturnRequest request, ReturnStage previousStage) {
        String details = "Inspection recorded: condition=" + request.getInspectionCondition()
                + ", disposition=" + request.getDisposition();
        writeEvent(request, "INSPECTION_RECORDED", previousStage, ReturnStage.INSPECTED, "inspector", details);
    }

    public void logRefundDecision(ReturnRequest request, ReturnStage previousStage, ReturnStage newStage, String decision) {
        String details = "Refund decision: " + decision;
        writeEvent(request, "REFUND_DECIDED", previousStage, newStage, "analyst", details);
    }

    public void logRefundCallback(ReturnRequest request, ReturnStage previousStage, String status) {
        String details = "Payment gateway callback: " + status;
        writeEvent(request, "SYSTEM_EVENT", previousStage, request.getStage(), "payment-gateway", details);
    }

    public void logDeleted(ReturnRequest request) {
        writeEvent(request, "RETURN_DELETED", request.getStage(), request.getStage(), "system", "Return request deleted");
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
                            ReturnStage previousStage,
                            ReturnStage newStage,
                            String actor,
                            String details) {
        if (auditServiceClient != null && auditServiceClient.isPresent()) {
            try {
                Map<String, Object> meta = new HashMap<>();
                if (request.getOrderId() != null) meta.put("orderId", request.getOrderId());
                if (request.getItemName() != null) meta.put("itemName", request.getItemName());
                if (request.getAmount() != null) meta.put("amount", request.getAmount());
                if (request.getRefundStatus() != null) meta.put("refundStatus", request.getRefundStatus().name());

                auditServiceClient.get().recordAudit(
                        request.getId(),
                        eventType,
                        actor,
                        previousStage != null ? previousStage.name() : null,
                        newStage != null ? newStage.name() : null,
                        details,
                        meta
                );
            } catch (Exception ex) {
                // AuditServiceClient.recordAudit() is @Async and already logs+swallows
                // its own transport failures at WARN, so this branch normally only
                // catches unexpected local errors (e.g. building the `meta` map).
                // Logged at WARN (not DEBUG) so it is not silently invisible in
                // production logging configurations, matching the level used for
                // the equivalent local MongoDB write failure below.
                log.warn("Could not dispatch audit event to Audit Service: {}", ex.getMessage());
            }
        }

        if (auditRepository.isEmpty()) {
            return;
        }

        ReturnAuditEvent event = new ReturnAuditEvent();
        event.setReturnRequestId(request.getId());
        event.setEventType(eventType);
        event.setStage(newStage);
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
