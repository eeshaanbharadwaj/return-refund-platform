package com.capsule.audit.controller;

import com.capsule.audit.dto.AuditLogResponse;
import com.capsule.audit.dto.AuditSummaryResponse;
import com.capsule.audit.dto.CreateAuditLogRequest;
import com.capsule.audit.model.ActionType;
import com.capsule.audit.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit-logs")
@CrossOrigin(origins = "*")
@Tag(name = "Audit Microservice", description = "Centralized immutable activity logging and compliance auditing")
public class AuditController {

    private final AuditLogService auditLogService;

    public AuditController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @PostMapping
    @Operation(summary = "Ingest business audit event", description = "Appends an immutable audit log entry into the centralized store")
    public ResponseEntity<AuditLogResponse> createAuditLog(@Valid @RequestBody CreateAuditLogRequest request) {
        AuditLogResponse response = auditLogService.createAuditLog(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Query audit logs", description = "Retrieves audit logs with optional filtering by returnRequestId, actor, or action")
    public ResponseEntity<List<AuditLogResponse>> getAuditLogs(
            @RequestParam(required = false) String returnRequestId,
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) ActionType action) {
        List<AuditLogResponse> list = auditLogService.getAuditLogs(returnRequestId, actor, action);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get audit log entry by ID")
    public ResponseEntity<AuditLogResponse> getById(@PathVariable String id) {
        AuditLogResponse response = auditLogService.getById(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/return/{returnRequestId}")
    @Operation(summary = "Get all audit events for a return request")
    public ResponseEntity<List<AuditLogResponse>> getByReturnRequestId(@PathVariable String returnRequestId) {
        List<AuditLogResponse> list = auditLogService.getAuditLogsByReturn(returnRequestId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/summary")
    @Operation(summary = "Get aggregate audit statistics", description = "Returns total event counts grouped by action and actor")
    public ResponseEntity<AuditSummaryResponse> getSummary() {
        AuditSummaryResponse summary = auditLogService.getAuditSummary();
        return ResponseEntity.ok(summary);
    }
}
