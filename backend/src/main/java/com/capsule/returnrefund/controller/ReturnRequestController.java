package com.capsule.returnrefund.controller;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.RecordInspectionRequest;
import com.capsule.returnrefund.dto.RefundDecisionRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.model.ReturnAuditEvent;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.service.ReturnRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST controller (web layer) — the entry point for HTTP requests.
 *
 * @RestController tells Spring every method returns JSON.
 * @RequestMapping sets the shared URL prefix for all endpoints below.
 * @CrossOrigin allows the React dev server (Vite on port 5173) to call this
 *   backend during development without CORS errors.
 */
@RestController
@RequestMapping("/api/returns")
@CrossOrigin(origins = "http://localhost:5173")
public class ReturnRequestController {

    private final ReturnRequestService service;

    // Constructor injection of the service layer.
    public ReturnRequestController(ReturnRequestService service) {
        this.service = service;
    }

    /**
     * POST /api/returns
     * Create a new return request. @Valid triggers DTO validation.
     * Returns 201 Created with the saved record.
     */
    @PostMapping
    public ResponseEntity<ReturnRequest> create(@Valid @RequestBody CreateReturnRequest request) {
        ReturnRequest created = service.createReturnRequest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * GET /api/returns
     * Get all return requests. Returns 200 OK with a JSON array.
     */
    @GetMapping
    public List<ReturnRequest> getAll() {
        return service.getAllReturnRequests();
    }

    /**
     * GET /api/returns/{id}
     * Get a single return request by its id. Returns 404 if not found.
     */
    @GetMapping("/{id}")
    public ReturnRequest getById(@PathVariable String id) {
        return service.getReturnRequestById(id);
    }

    /**
     * GET /api/returns/{id}/events
     * Returns audit timeline entries stored in MongoDB for this return.
     */
    @GetMapping("/{id}/events")
    public List<ReturnAuditEvent> getAuditEvents(@PathVariable String id) {
        return service.getAuditEvents(id);
    }

    /**
     * PUT /api/returns/{id}/status
     * Update the stage/status of an existing return request.
     */
    @PutMapping("/{id}/status")
    public ReturnRequest updateStatus(@PathVariable String id,
                                      @Valid @RequestBody UpdateStatusRequest request) {
        return service.updateStatus(id, request);
    }

    /**
     * GET /api/returns/inspection-queue
     * Returns rows for the Warehouse Inspector queue.
     */
    @GetMapping("/inspection-queue")
    public List<Map<String, Object>> getInspectionQueue() {
        return service.getInspectionQueue();
    }

    /**
     * PUT /api/returns/{id}/inspection
     * Records condition + disposition and marks the return as INSPECTED.
     */
    @PutMapping("/{id}/inspection")
    public ReturnRequest recordInspection(@PathVariable String id,
                                          @Valid @RequestBody RecordInspectionRequest request) {
        return service.recordInspection(id, request);
    }

    /**
     * GET /api/returns/analyst/dashboard
     * Returns pending approvals and reconciliation data.
     */
    @GetMapping("/analyst/dashboard")
    public Map<String, Object> getAnalystDashboard() {
        return service.getAnalystDashboard();
    }

    /**
     * PUT /api/returns/{id}/decision
     * Apply analyst decision: APPROVE or REJECT.
     */
    @PutMapping("/{id}/decision")
    public ReturnRequest decideRefund(@PathVariable String id,
                                      @Valid @RequestBody RefundDecisionRequest request) {
        return service.decideRefund(id, request);
    }

    /**
     * POST /api/returns/{id}/refund-callback
     * Simulated payment-gateway callback after an approved refund.
     */
    @PostMapping("/{id}/refund-callback")
    public ReturnRequest refundCallback(@PathVariable String id,
                                        @Valid @RequestBody com.capsule.returnrefund.dto.RefundCallbackRequest request) {
        return service.applyRefundCallback(id, request);
    }

    /**
     * GET /api/returns/operations/analytics
     * Returns aggregated operations analytics payload.
     */
    @GetMapping("/operations/analytics")
    public Map<String, Object> getOperationsAnalytics() {
        return service.getOperationsAnalytics();
    }

    /**
     * DELETE /api/returns/{id}
     * Delete a specific return request. Returns 204 No Content on success.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReturn(@PathVariable String id) {
        service.deleteReturnRequest(id);
        return ResponseEntity.noContent().build();
    }
}
