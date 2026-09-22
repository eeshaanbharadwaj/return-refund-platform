package com.capsule.returnrefund.service;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.RecordInspectionRequest;
import com.capsule.returnrefund.dto.RefundCallbackRequest;
import com.capsule.returnrefund.dto.RefundDecisionRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.client.NotificationServiceClient;
import com.capsule.returnrefund.client.FraudRiskServiceClient;
import com.capsule.returnrefund.model.Disposition;
import com.capsule.returnrefund.model.InspectionCondition;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Service (business-logic) layer.
 *
 * The controller stays thin and delegates all the real work here: turning a
 * request DTO into an entity, saving it, fetching records and updating status.
 * We use constructor injection so the repository is easy to mock in tests.
 */
@Service
public class ReturnRequestService {

    private static final Logger log = LoggerFactory.getLogger(ReturnRequestService.class);

    private final ReturnRequestRepository repository;
    private final ReturnAuditTrailService auditTrailService;
    private final Optional<NotificationServiceClient> notificationServiceClient;
    private final Optional<FraudRiskServiceClient> fraudRiskServiceClient;
    private final MeterRegistry meterRegistry;

    @Autowired
    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService,
                                Optional<NotificationServiceClient> notificationServiceClient,
                                Optional<FraudRiskServiceClient> fraudRiskServiceClient,
                                MeterRegistry meterRegistry) {
        this.repository = repository;
        this.auditTrailService = auditTrailService;
        this.notificationServiceClient = notificationServiceClient;
        this.fraudRiskServiceClient = fraudRiskServiceClient;
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService,
                                Optional<NotificationServiceClient> notificationServiceClient) {
        this(repository, auditTrailService, notificationServiceClient, Optional.empty(), new SimpleMeterRegistry());
    }

    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService) {
        this(repository, auditTrailService, Optional.empty(), Optional.empty(), new SimpleMeterRegistry());
    }

    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService,
                                Optional<NotificationServiceClient> notificationServiceClient,
                                MeterRegistry meterRegistry) {
        this(repository, auditTrailService, notificationServiceClient, Optional.empty(), meterRegistry);
    }

    /**
     * Safe metric recording helper ensuring that metric failure never interrupts business flows.
     */
    private void recordMetricSafely(Runnable runnable) {
        try {
            runnable.run();
        } catch (Exception ex) {
            log.warn("Failed to record metric: {}", ex.getMessage());
        }
    }

    private Timer.Sample startTimerSafely() {
        try {
            return Timer.start(meterRegistry);
        } catch (Exception ex) {
            log.warn("Failed to start timer metric: {}", ex.getMessage());
            return null;
        }
    }

    private void stopTimerSafely(Timer.Sample sample, String timerName) {
        if (sample != null) {
            try {
                sample.stop(Timer.builder(timerName)
                        .publishPercentileHistogram()
                        .register(meterRegistry));
            } catch (Exception ex) {
                log.warn("Failed to stop timer metric {}: {}", timerName, ex.getMessage());
            }
        }
    }

    /**
     * Fire-and-forget helper used by every lifecycle method below to notify
     * the customer of a state change. Notification failures must never break
     * the return/refund workflow itself, so any exception raised while
     * building or sending the notification (e.g. the notification-service
     * being unreachable) is caught here and logged at WARN instead of
     * propagating - the caller's primary operation (save/update) has already
     * completed successfully by the time this runs.
     */
    private void dispatchNotification(java.util.function.Consumer<com.capsule.returnrefund.client.NotificationServiceClient> consumer) {
        if (notificationServiceClient != null && notificationServiceClient.isPresent()) {
            try {
                consumer.accept(notificationServiceClient.get());
            } catch (Exception ex) {
                log.warn("Failed to dispatch customer notification: {}", ex.getMessage());
            }
        }
    }

    private void applyRiskAssessment(ReturnRequest returnRequest) {
        FraudRiskServiceClient.RiskAssessment assessment = fraudRiskServiceClient == null
                ? FraudRiskServiceClient.RiskAssessment.unscored()
                : fraudRiskServiceClient
                        .map(client -> client.score(returnRequest))
                        .orElseGet(FraudRiskServiceClient.RiskAssessment::unscored);
        returnRequest.setRiskScore(assessment.riskScore());
        returnRequest.setRiskBand(assessment.riskBand());
        returnRequest.setRiskFactors(assessment.riskFactors());
    }

    /** Create a new return request. Sets the initial stage and requested date. */
    public ReturnRequest createReturnRequest(CreateReturnRequest input) {
        ReturnRequest returnRequest = new ReturnRequest();
        returnRequest.setOrderId(input.getOrderId());
        returnRequest.setItemId(input.getItemId());
        returnRequest.setItemName(input.getItemName());
        returnRequest.setReason(input.getReason());
        returnRequest.setAmount(input.getAmount());

        // Backend decides these values, not the client.
        returnRequest.setStage(ReturnStage.REQUESTED);
        returnRequest.setRequestedAt(LocalDate.now());
        returnRequest.setRefundStatus(RefundStatus.PENDING);

        ReturnRequest saved = repository.save(returnRequest);
        auditTrailService.logCreated(saved);

        recordMetricSafely(() -> meterRegistry.counter("capsule_return_requests_total", "status", "created").increment());

        dispatchNotification(client -> client.sendNotification(
                saved.getId(),
                customerRecipient(saved),
                "RETURN_CREATED",
                "EMAIL",
                Map.of("itemName", saved.getItemName() != null ? saved.getItemName() : "",
                        "amount", saved.getAmount() != null ? saved.getAmount() : 0.0)
        ));

        return saved;
    }

    /** Return every return request in the database. */
    public List<ReturnRequest> getAllReturnRequests() {
        return repository.findAll();
    }

    /** Find one return request by id, or throw a 404-friendly exception. */
    public ReturnRequest getReturnRequestById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ReturnNotFoundException(id));
    }

    /**
     * Ordered lifecycle used to guard {@link #updateStatus}. Position in this
     * list defines the only legal forward step (advance by exactly one stage);
     * any other target (skipping ahead, or moving backward) is rejected.
     * This closes DEF-003 (documented in docs/Testing.md) without changing the
     * existing enum values or wire format.
     */
    private static final List<ReturnStage> STAGE_ORDER = List.of(
            ReturnStage.REQUESTED,
            ReturnStage.RECEIVED,
            ReturnStage.INSPECTED,
            ReturnStage.REFUND_APPROVED,
            ReturnStage.REFUNDED
    );

    /** Update the stage/status of an existing return request. */
    public ReturnRequest updateStatus(String id, UpdateStatusRequest input) {
        // Reuse the lookup above so we get the same not-found behaviour.
        ReturnRequest existing = getReturnRequestById(id);
        ReturnStage previousStage = existing.getStage();
        ReturnStage targetStage = input.getStage();

        validateStageTransition(previousStage, targetStage);

        existing.setStage(targetStage);
        if (targetStage == ReturnStage.RECEIVED || targetStage == ReturnStage.INSPECTED) {
            applyRiskAssessment(existing);
        }
        ReturnRequest saved = repository.save(existing);
        auditTrailService.logStatusUpdated(saved, previousStage, input.getStage());

        dispatchNotification(client -> client.sendNotification(
                saved.getId(),
                customerRecipient(saved),
                "STATUS_UPDATED",
                "EMAIL",
                Map.of("stage", saved.getStage() != null ? saved.getStage().name() : "",
                        "itemName", saved.getItemName() != null ? saved.getItemName() : "")
        ));

        return saved;
    }

    /** Build inspector queue payload from stored return requests. */
    public List<Map<String, Object>> getInspectionQueue() {
        List<ReturnRequest> rows = repository.findAll();
        List<Map<String, Object>> queue = new ArrayList<>();

        for (ReturnRequest row : rows) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", String.valueOf(row.getId()));
            item.put("orderId", row.getOrderId());
            item.put("itemName", row.getItemName());
            item.put("customerName", syntheticCustomerName(row.getOrderId()));
            item.put("requestedAt", row.getRequestedAt());
            item.put("amount", row.getAmount());
            item.put("status", toInspectionStatus(row.getStage()));
            item.put("condition", toConditionValue(row.getInspectionCondition()));
            item.put("disposition", toDispositionValue(row.getDisposition()));
            queue.add(item);
        }

        return queue;
    }

    /** Record inspection details and mark return as inspected. */
    public ReturnRequest recordInspection(String id, RecordInspectionRequest input) {
        ReturnRequest existing = getReturnRequestById(id);
        ReturnStage previousStage = existing.getStage();

        if (previousStage != ReturnStage.RECEIVED) {
            throw new IllegalArgumentException(
                    "Cannot record inspection for return in stage " + previousStage
                            + ": the return must be RECEIVED before inspection.");
        }

        existing.setInspectionCondition(input.getCondition());
        existing.setDisposition(input.getDisposition());
        existing.setInspectedAt(LocalDate.now());
        existing.setStage(ReturnStage.INSPECTED);
        applyRiskAssessment(existing);

        ReturnRequest saved = repository.save(existing);
        auditTrailService.logInspection(saved, previousStage);

        dispatchNotification(client -> client.sendNotification(
                saved.getId(),
                customerRecipient(saved),
                "RETURN_INSPECTED",
                "EMAIL",
                Map.of(
                        "condition", String.valueOf(saved.getInspectionCondition()),
                        "disposition", String.valueOf(saved.getDisposition()),
                        "itemName", saved.getItemName() != null ? saved.getItemName() : ""
                )
        ));

        return saved;
    }

    /** Build analyst dashboard payload from stored return requests. */
    public Map<String, Object> getAnalystDashboard() {
        List<ReturnRequest> rows = repository.findAll();
        List<Map<String, Object>> pending = new ArrayList<>();
        List<Map<String, Object>> reconciliation = new ArrayList<>();

        for (ReturnRequest row : rows) {
            if (row.getStage() == ReturnStage.INSPECTED && row.getRefundStatus() == RefundStatus.PENDING) {
                Map<String, Object> pendingRow = new HashMap<>();
                pendingRow.put("id", String.valueOf(row.getId()));
                pendingRow.put("orderId", row.getOrderId());
                pendingRow.put("itemName", row.getItemName());
                pendingRow.put("customerName", syntheticCustomerName(row.getOrderId()));
                pendingRow.put("amount", row.getAmount());
                pendingRow.put("outcome", toConditionValue(row.getInspectionCondition()));
                pendingRow.put("inspectedAt", row.getInspectedAt() != null ? row.getInspectedAt() : row.getRequestedAt());
                pendingRow.put("riskScore", row.getRiskScore());
                pendingRow.put("riskBand", row.getRiskBand());
                pendingRow.put("riskFactors", row.getRiskFactors());
                pending.add(pendingRow);
            }

            if (row.getRefundStatus() != null && row.getStage() != ReturnStage.REQUESTED) {
                Map<String, Object> reconciliationRow = new HashMap<>();
                reconciliationRow.put("id", String.valueOf(row.getId()));
                reconciliationRow.put("orderId", row.getOrderId());
                reconciliationRow.put("itemName", row.getItemName());
                reconciliationRow.put("amount", row.getAmount());
                reconciliationRow.put("status", toRefundStatusValue(row.getRefundStatus()));
                reconciliationRow.put("stage", row.getStage() != null ? row.getStage().name() : "");
                reconciliationRow.put("updatedAt", row.getInspectedAt() != null ? row.getInspectedAt() : row.getRequestedAt());
                reconciliation.add(reconciliationRow);
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("pending", pending);
        response.put("reconciliation", reconciliation);
        return response;
    }

    /** Apply analyst approve/reject decision on an inspected refund. */
    public ReturnRequest decideRefund(String id, RefundDecisionRequest input) {
        ReturnRequest existing = getReturnRequestById(id);

        // TC-024 / DEF-003 residual-gap fix: a refund can only be decided once
        // the item has actually been inspected. Without this guard an analyst
        // could approve/reject a return that is still REQUESTED or RECEIVED,
        // bypassing the warehouse inspection step entirely.
        if (existing.getStage() != ReturnStage.INSPECTED) {
            throw new IllegalArgumentException(
                    "Cannot decide refund for return in stage " + existing.getStage()
                            + ": the return must be INSPECTED before a refund decision can be made.");
        }

        String decision = input.getDecision() == null ? "" : input.getDecision().trim().toUpperCase(Locale.ROOT);
        ReturnStage previousStage = existing.getStage();

        if ("APPROVE".equals(decision)) {
            existing.setStage(ReturnStage.REFUND_APPROVED);
            existing.setRefundStatus(RefundStatus.APPROVED);
            ReturnRequest saved = repository.save(existing);
            auditTrailService.logRefundDecision(saved, previousStage, ReturnStage.REFUND_APPROVED, "APPROVE");

            recordMetricSafely(() -> meterRegistry.counter("capsule_return_requests_total", "status", "approved").increment());

            dispatchNotification(client -> client.sendNotification(
                    saved.getId(),
                    customerRecipient(saved),
                    "REFUND_APPROVED",
                    "EMAIL",
                    Map.of("amount", saved.getAmount() != null ? saved.getAmount() : 0.0)
            ));

            return saved;
        }

        if ("REJECT".equals(decision)) {
            existing.setStage(ReturnStage.INSPECTED);
            existing.setRefundStatus(RefundStatus.FAILED);
            ReturnRequest saved = repository.save(existing);
            auditTrailService.logRefundDecision(saved, previousStage, ReturnStage.INSPECTED, "REJECT");

            recordMetricSafely(() -> meterRegistry.counter("capsule_return_requests_total", "status", "rejected").increment());

            dispatchNotification(client -> client.sendNotification(
                    saved.getId(),
                    customerRecipient(saved),
                    "REFUND_REJECTED",
                    "EMAIL",
                    Map.of("reason", "Warehouse inspection rejection")
            ));

            return saved;
        }

        throw new IllegalArgumentException("decision must be APPROVE or REJECT");
    }

    /** Apply a payment-gateway style callback after refund approval. */
    public ReturnRequest applyRefundCallback(String id, RefundCallbackRequest input) {
        Timer.Sample sample = startTimerSafely();
        try {
            ReturnRequest existing = getReturnRequestById(id);

            // DEF-002 fix: if this exact idempotencyKey was already applied to this
            // return, treat the callback as a safe no-op retry (e.g. payment-gateway
            // webhook redelivery) and return the current state as-is instead of
            // re-saving and re-logging the same financial event a second time.
            String requestedKey = input.getIdempotencyKey();
            String status = input.getStatus() == null ? "" : input.getStatus().trim().toUpperCase(Locale.ROOT);

            if (requestedKey != null && requestedKey.equals(existing.getLastRefundCallbackIdempotencyKey())) {
                boolean sameOutcome = ("SUCCESS".equals(status) && existing.getRefundStatus() == RefundStatus.PAID)
                        || ("FAILED".equals(status) && existing.getRefundStatus() == RefundStatus.FAILED);
                if (sameOutcome) {
                    log.info("Duplicate refund callback ignored for return {} (idempotencyKey={})", id, requestedKey);
                    return existing;
                }
                throw new IllegalArgumentException(
                        "Conflicting refund callback for idempotencyKey " + requestedKey + ".");
            }

            ReturnStage previousStage = existing.getStage();

            if ("SUCCESS".equals(status)) {
                if (previousStage != ReturnStage.REFUND_APPROVED) {
                    throw new IllegalArgumentException(
                            "Cannot apply successful refund callback for return in stage " + previousStage
                                    + ": the return must be REFUND_APPROVED first.");
                }
                existing.setStage(ReturnStage.REFUNDED);
                existing.setRefundStatus(RefundStatus.PAID);
            } else if ("FAILED".equals(status)) {
                existing.setRefundStatus(RefundStatus.FAILED);
            } else {
                throw new IllegalArgumentException("status must be SUCCESS or FAILED");
            }

            existing.setLastRefundCallbackIdempotencyKey(requestedKey);

            ReturnRequest saved = repository.save(existing);
            auditTrailService.logRefundCallback(saved, previousStage, status);

            if ("SUCCESS".equals(status)) {
                recordMetricSafely(() -> meterRegistry.counter("capsule_refunds_processed_total", "outcome", "success").increment());
            } else {
                recordMetricSafely(() -> meterRegistry.counter("capsule_refunds_processed_total", "outcome", "failed").increment());
            }

            dispatchNotification(client -> client.sendNotification(
                    saved.getId(),
                    customerRecipient(saved),
                    "STATUS_UPDATED",
                    "EMAIL",
                    Map.of(
                            "stage", saved.getStage() != null ? saved.getStage().name() : "",
                            "itemName", saved.getItemName() != null ? saved.getItemName() : "",
                            "transactionId", input.getTransactionId() != null ? input.getTransactionId() : ""
                    )
            ));

            return saved;
        } finally {
            stopTimerSafely(sample, "capsule_refund_processing_duration_seconds");
        }
    }

    /** Build operations analytics payload from return records. */
    public Map<String, Object> getOperationsAnalytics() {
        return computeLocalOperationsAnalytics();
    }

    private Map<String, Object> computeLocalOperationsAnalytics() {
        List<ReturnRequest> rows = repository.findAll();

        int totalReturns = rows.size();
        long approvedCount = rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.APPROVED).count();
        long paidCount = rows.stream().filter(r -> r.getStage() == ReturnStage.REFUNDED || r.getRefundStatus() == RefundStatus.PAID).count();
        double totalAmount = rows.stream().mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum();

        double avgDays = rows.stream()
                .map(ReturnRequest::getRequestedAt)
                .filter(d -> d != null)
                .mapToLong(d -> ChronoUnit.DAYS.between(d, LocalDate.now()))
                .average()
                .orElse(0);

        long successful = rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.APPROVED || r.getRefundStatus() == RefundStatus.PAID).count();
        long decided = rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.APPROVED || r.getRefundStatus() == RefundStatus.PAID || r.getRefundStatus() == RefundStatus.FAILED).count();
        int successRate = decided == 0 ? 0 : (int) Math.round((successful * 100.0) / decided);

        List<Map<String, Object>> kpis = new ArrayList<>();
        kpis.add(kpi("total_returns", "Total returns", String.valueOf(totalReturns), "Across all workflow stages", null, null));
        kpis.add(kpi("avg_processing", "Avg processing time", String.format(Locale.ROOT, "%.1f days", avgDays), "From request date to today", null, null));
        kpis.add(kpi("recovery_value", "Recovery value", inr(totalAmount), "Gross amount currently tracked", null, null));
        kpis.add(kpi("success_rate", "Refund success rate", successRate + "%", "Approved/Paid vs all decided refunds", null, null));

        List<Map<String, Object>> ageing = List.of(
                ageingBucket("0-2 days", rows, 0, 2),
                ageingBucket("3-5 days", rows, 3, 5),
                ageingBucket("6-10 days", rows, 6, 10),
                ageingBucket("11+ days", rows, 11, Integer.MAX_VALUE)
        );

        List<Map<String, Object>> refundStatus = List.of(
                statusSlice("Pending", rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.PENDING).count()),
                statusSlice("Approved", approvedCount),
                statusSlice("Paid", paidCount),
                statusSlice("Failed", rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.FAILED).count())
        );

        List<Map<String, Object>> recovery = List.of(
                recoverySlice("Resale", rows.stream().filter(r -> r.getDisposition() == Disposition.RESALE).mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum()),
                recoverySlice("Refurbish", rows.stream().filter(r -> r.getDisposition() == Disposition.REFURBISH).mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum()),
                recoverySlice("Dispose", rows.stream().filter(r -> r.getDisposition() == Disposition.DISPOSE).mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum())
        );

        Map<String, Object> response = new HashMap<>();
        response.put("kpis", kpis);
        response.put("ageing", ageing);
        response.put("refundStatus", refundStatus);
        response.put("recovery", recovery);
        return response;
    }

    /** Delete an existing return request by its identifier. */
    public void deleteReturnRequest(String id) {
        ReturnRequest existing = getReturnRequestById(id);
        auditTrailService.logDeleted(existing);
        repository.delete(existing);
    }

    /** Get the audit timeline events for one return request. */
    public List<com.capsule.returnrefund.model.ReturnAuditEvent> getAuditEvents(String id) {
        // Keep 404 behavior consistent if the return itself does not exist.
        getReturnRequestById(id);
        return auditTrailService.getEvents(id);
    }

    /**
     * DEF-003 fix: enforce a strict, single-step forward lifecycle for
     * {@code PUT /{id}/status}. Rejects backward regressions and any
     * forward skip of more than one stage. {@code null} previousStage
     * (should not normally happen once a return is created) is treated
     * permissively to avoid masking unrelated data issues with a confusing
     * validation error.
     */
    private void validateStageTransition(ReturnStage previousStage, ReturnStage targetStage) {
        if (targetStage == null) {
            throw new IllegalArgumentException("stage is required");
        }
        if (previousStage == null || previousStage == targetStage) {
            return;
        }

        int previousIndex = STAGE_ORDER.indexOf(previousStage);
        int targetIndex = STAGE_ORDER.indexOf(targetStage);

        if (previousIndex < 0 || targetIndex < 0 || targetIndex != previousIndex + 1) {
            throw new IllegalArgumentException(
                    "Invalid stage transition from " + previousStage + " to " + targetStage
                            + ": stages must advance one step at a time ("
                            + "REQUESTED -> RECEIVED -> INSPECTED -> REFUND_APPROVED -> REFUNDED) and cannot move backward.");
        }
    }

    private String customerRecipient(ReturnRequest request) {
        String orderId = request.getOrderId() == null || request.getOrderId().isBlank()
                ? "unknown"
                : request.getOrderId();
        return "customer+" + orderId + "@capsule.local";
    }

    private String syntheticCustomerName(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            return "Customer";
        }
        return "Customer " + orderId;
    }

    private String toInspectionStatus(ReturnStage stage) {
        if (stage == ReturnStage.REQUESTED) {
            return "awaiting_receipt";
        }
        if (stage == ReturnStage.RECEIVED) {
            return "awaiting_inspection";
        }
        return "inspected";
    }

    private String toConditionValue(InspectionCondition condition) {
        if (condition == null) {
            return "good";
        }
        return switch (condition) {
            case GOOD -> "good";
            case DAMAGED -> "damaged";
            case MISSING_PARTS -> "missing_parts";
        };
    }

    private String toDispositionValue(Disposition disposition) {
        if (disposition == null) {
            return null;
        }
        return switch (disposition) {
            case RESALE -> "resale";
            case REFURBISH -> "refurbish";
            case DISPOSE -> "dispose";
        };
    }

    private String toRefundStatusValue(RefundStatus status) {
        if (status == null) {
            return "pending";
        }
        return switch (status) {
            case PENDING -> "pending";
            case APPROVED -> "approved";
            case PAID -> "paid";
            case FAILED -> "failed";
        };
    }

    private Map<String, Object> kpi(String id, String label, String value, String caption, String delta, String trend) {
        Map<String, Object> row = new HashMap<>();
        row.put("id", id);
        row.put("label", label);
        row.put("value", value);
        row.put("caption", caption);
        row.put("delta", delta);
        row.put("trend", trend);
        return row;
    }

    private Map<String, Object> ageingBucket(String label, List<ReturnRequest> rows, int minDays, int maxDays) {
        long count = rows.stream()
                .map(ReturnRequest::getRequestedAt)
                .filter(d -> d != null)
                .mapToLong(d -> ChronoUnit.DAYS.between(d, LocalDate.now()))
                .filter(days -> days >= minDays && days <= maxDays)
                .count();

        Map<String, Object> row = new HashMap<>();
        row.put("bucket", label);
        row.put("count", count);
        return row;
    }

    private Map<String, Object> statusSlice(String status, long count) {
        Map<String, Object> row = new HashMap<>();
        row.put("status", status);
        row.put("count", count);
        return row;
    }

    private Map<String, Object> recoverySlice(String disposition, double value) {
        Map<String, Object> row = new HashMap<>();
        row.put("disposition", disposition);
        row.put("value", value);
        return row;
    }

    private String inr(double value) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("en", "IN"));
        nf.setMaximumFractionDigits(0);
        return nf.format(value);
    }
}
