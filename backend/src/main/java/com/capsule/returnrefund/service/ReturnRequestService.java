package com.capsule.returnrefund.service;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.RecordInspectionRequest;
import com.capsule.returnrefund.dto.RefundDecisionRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.model.Disposition;
import com.capsule.returnrefund.model.InspectionCondition;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import org.springframework.stereotype.Service;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Service (business-logic) layer.
 *
 * The controller stays thin and delegates all the real work here: turning a
 * request DTO into an entity, saving it, fetching records and updating status.
 * We use constructor injection so the repository is easy to mock in tests.
 */
@Service
public class ReturnRequestService {

    private final ReturnRequestRepository repository;
    private final ReturnAuditTrailService auditTrailService;

    // Constructor injection: Spring passes in the repository automatically.
    public ReturnRequestService(ReturnRequestRepository repository,
                                ReturnAuditTrailService auditTrailService) {
        this.repository = repository;
        this.auditTrailService = auditTrailService;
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

    /** Update the stage/status of an existing return request. */
    public ReturnRequest updateStatus(String id, UpdateStatusRequest input) {
        // Reuse the lookup above so we get the same not-found behaviour.
        ReturnRequest existing = getReturnRequestById(id);
        ReturnStage previousStage = existing.getStage();
        existing.setStage(input.getStage());
        ReturnRequest saved = repository.save(existing);
        auditTrailService.logStatusUpdated(saved, previousStage, input.getStage());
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

        existing.setInspectionCondition(input.getCondition());
        existing.setDisposition(input.getDisposition());
        existing.setInspectedAt(LocalDate.now());
        existing.setStage(ReturnStage.INSPECTED);

        ReturnRequest saved = repository.save(existing);
        auditTrailService.logStatusUpdated(saved, previousStage, ReturnStage.INSPECTED);
        return saved;
    }

    /** Build analyst dashboard payload from stored return requests. */
    public Map<String, Object> getAnalystDashboard() {
        List<ReturnRequest> rows = repository.findAll();
        List<Map<String, Object>> pending = new ArrayList<>();
        List<Map<String, Object>> reconciliation = new ArrayList<>();

        for (ReturnRequest row : rows) {
            if (row.getStage() == ReturnStage.INSPECTED && row.getRefundStatus() == RefundStatus.PENDING) {
                Map<String, Object> p = new HashMap<>();
                p.put("id", String.valueOf(row.getId()));
                p.put("orderId", row.getOrderId());
                p.put("itemName", row.getItemName());
                p.put("customerName", syntheticCustomerName(row.getOrderId()));
                p.put("amount", row.getAmount());
                p.put("outcome", toConditionValue(row.getInspectionCondition()));
                p.put("inspectedAt", row.getInspectedAt() != null ? row.getInspectedAt() : row.getRequestedAt());
                pending.add(p);
            }

            if (row.getRefundStatus() != null && row.getStage() != ReturnStage.REQUESTED) {
                Map<String, Object> r = new HashMap<>();
                r.put("id", String.valueOf(row.getId()));
                r.put("orderId", row.getOrderId());
                r.put("itemName", row.getItemName());
                r.put("amount", row.getAmount());
                r.put("status", toRefundStatusValue(row.getRefundStatus()));
                r.put("updatedAt", row.getInspectedAt() != null ? row.getInspectedAt() : row.getRequestedAt());
                reconciliation.add(r);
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

        String decision = input.getDecision() == null ? "" : input.getDecision().trim().toUpperCase(Locale.ROOT);
        ReturnStage previousStage = existing.getStage();

        if ("APPROVE".equals(decision)) {
            existing.setStage(ReturnStage.REFUND_APPROVED);
            existing.setRefundStatus(RefundStatus.APPROVED);
            ReturnRequest saved = repository.save(existing);
            auditTrailService.logStatusUpdated(saved, previousStage, ReturnStage.REFUND_APPROVED);
            return saved;
        }

        if ("REJECT".equals(decision)) {
            existing.setStage(ReturnStage.INSPECTED);
            existing.setRefundStatus(RefundStatus.FAILED);
            ReturnRequest saved = repository.save(existing);
            auditTrailService.logStatusUpdated(saved, previousStage, ReturnStage.INSPECTED);
            return saved;
        }

        throw new IllegalArgumentException("decision must be APPROVE or REJECT");
    }

    /** Build operations analytics payload from return records. */
    public Map<String, Object> getOperationsAnalytics() {
        List<ReturnRequest> rows = repository.findAll();

        int totalReturns = rows.size();
        long approvedCount = rows.stream().filter(r -> r.getRefundStatus() == RefundStatus.APPROVED).count();
        long paidCount = rows.stream().filter(r -> r.getStage() == ReturnStage.REFUNDED || r.getRefundStatus() == RefundStatus.PAID).count();
        double totalAmount = rows.stream().mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount()).sum();
        double recoveryValue = rows.stream()
                .filter(r -> r.getDisposition() == Disposition.RESALE || r.getDisposition() == Disposition.REFURBISH)
                .mapToDouble(r -> r.getAmount() == null ? 0 : r.getAmount())
                .sum();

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
