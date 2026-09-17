package com.capsule.audit;

import com.capsule.audit.dto.AuditLogResponse;
import com.capsule.audit.dto.AuditSummaryResponse;
import com.capsule.audit.dto.CreateAuditLogRequest;
import com.capsule.audit.model.ActionType;
import com.capsule.audit.model.AuditLogEntry;
import com.capsule.audit.repository.AuditLogRepository;
import com.capsule.audit.service.AuditLogService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository repository;

    private MeterRegistry meterRegistry;
    private AuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        auditLogService = new AuditLogService(Optional.of(repository), meterRegistry);
    }

    @Test
    void createAuditLog_shouldSaveAndReturnResponse() {
        CreateAuditLogRequest req = new CreateAuditLogRequest();
        req.setReturnRequestId("RET-999");
        req.setAction(ActionType.INSPECTION_RECORDED);
        req.setActor("warehouse_inspector");
        req.setPreviousState("REQUESTED");
        req.setNewState("INSPECTED");
        req.setDetails("Item received in GOOD condition");
        req.setMetadata(Map.of("condition", "GOOD", "disposition", "RESALE"));

        when(repository.save(any(AuditLogEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuditLogResponse response = auditLogService.createAuditLog(req);

        assertNotNull(response);
        assertEquals("RET-999", response.getReturnRequestId());
        assertEquals(ActionType.INSPECTION_RECORDED, response.getAction());
        assertEquals("warehouse_inspector", response.getActor());
        assertEquals("REQUESTED", response.getPreviousState());
        assertEquals("INSPECTED", response.getNewState());
        assertEquals(1.0, meterRegistry.get("capsule_audit_events_written_total")
                .tag("event_type", "inspection_recorded")
                .counter().count());
    }

    @Test
    void getAuditSummary_shouldCalculateAggregates() {
        AuditLogEntry e1 = new AuditLogEntry();
        e1.setId("e1");
        e1.setReturnRequestId("RET-1");
        e1.setAction(ActionType.RETURN_CREATED);
        e1.setActor("customer");
        e1.setTimestamp(LocalDateTime.now());

        AuditLogEntry e2 = new AuditLogEntry();
        e2.setId("e2");
        e2.setReturnRequestId("RET-1");
        e2.setAction(ActionType.INSPECTION_RECORDED);
        e2.setActor("inspector");
        e2.setTimestamp(LocalDateTime.now());

        when(repository.findAll()).thenReturn(List.of(e1, e2));

        AuditSummaryResponse summary = auditLogService.getAuditSummary();

        assertNotNull(summary);
        assertEquals(2, summary.getTotalEvents());
        assertEquals(1, summary.getUniqueReturnsTracked());
        assertEquals(1L, summary.getEventsByAction().get("RETURN_CREATED"));
        assertEquals(1L, summary.getEventsByAction().get("INSPECTION_RECORDED"));
    }
}
