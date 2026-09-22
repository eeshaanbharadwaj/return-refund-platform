package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.RecordInspectionRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.client.FraudRiskServiceClient;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.model.RiskBand;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import com.capsule.returnrefund.service.ReturnAuditTrailService;
import com.capsule.returnrefund.service.ReturnRequestService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReturnRequestServiceTest {

    @Mock
    private ReturnRequestRepository repository;

    @Mock
    private ReturnAuditTrailService auditTrailService;

    private MeterRegistry meterRegistry;
    private ReturnRequestService service;

    private ReturnRequest existing;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        service = new ReturnRequestService(repository, auditTrailService, Optional.empty(), meterRegistry);

        existing = new ReturnRequest();
        existing.setId("1");
        existing.setOrderId("ORD-1001");
        existing.setItemId("ITEM-1");
        existing.setItemName("Wireless Headphones");
        existing.setReason("defective");
        existing.setAmount(59.99);
        existing.setRequestedAt(LocalDate.now());
        existing.setStage(ReturnStage.REQUESTED);
    }

    @Test
    void shouldCreateReturnRequest() {
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-1002");
        request.setItemId("ITEM-2");
        request.setItemName("Running Shoes");
        request.setReason("wrong_size");
        request.setAmount(89.00);

        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> {
            ReturnRequest saved = invocation.getArgument(0);
            saved.setId("2");
            return saved;
        });

        ReturnRequest created = service.createReturnRequest(request);

        assertNotNull(created);
        assertEquals("ORD-1002", created.getOrderId());
        assertEquals(ReturnStage.REQUESTED, created.getStage());
        assertEquals("2", created.getId());
        assertEquals(1.0, meterRegistry.get("capsule_return_requests_total")
                .tag("status", "created").counter().count());
    }

    @Test
    void shouldGetReturnRequestById() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        ReturnRequest result = service.getReturnRequestById("1");

        assertEquals("ORD-1001", result.getOrderId());
    }

    @Test
    void shouldThrowWhenReturnDoesNotExist() {
        when(repository.findById("999")).thenReturn(Optional.empty());

        assertThrows(ReturnNotFoundException.class, () -> service.getReturnRequestById("999"));
    }

    @Test
    void shouldUpdateStatus() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.capsule.returnrefund.dto.UpdateStatusRequest update =
                new com.capsule.returnrefund.dto.UpdateStatusRequest();
        update.setStage(ReturnStage.RECEIVED);

        ReturnRequest result = service.updateStatus("1", update);

        assertEquals(ReturnStage.RECEIVED, result.getStage());
        verify(repository).save(any(ReturnRequest.class));
        verify(auditTrailService).logStatusUpdated(any(ReturnRequest.class), eq(ReturnStage.REQUESTED), eq(ReturnStage.RECEIVED));
    }

    @Test
    void shouldRecordInspectionOnlyAfterReceipt() {
        existing.setStage(ReturnStage.RECEIVED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RecordInspectionRequest inspection = new RecordInspectionRequest();
        inspection.setCondition(com.capsule.returnrefund.model.InspectionCondition.GOOD);
        inspection.setDisposition(com.capsule.returnrefund.model.Disposition.RESALE);

        ReturnRequest result = service.recordInspection("1", inspection);

        assertEquals(ReturnStage.INSPECTED, result.getStage());
        verify(repository).save(existing);
        verify(auditTrailService).logInspection(existing, ReturnStage.RECEIVED);
    }

    @Test
    void shouldPersistRiskAssessmentWhenReturnIsReceived() {
        FraudRiskServiceClient fraudRiskServiceClient = mock(FraudRiskServiceClient.class);
        ReturnRequestService serviceWithRisk = new ReturnRequestService(
                repository, auditTrailService, Optional.empty(), Optional.of(fraudRiskServiceClient), meterRegistry);
        UpdateStatusRequest update = new UpdateStatusRequest();
        update.setStage(ReturnStage.RECEIVED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(fraudRiskServiceClient.score(existing)).thenReturn(
                new FraudRiskServiceClient.RiskAssessment(72.5, RiskBand.HIGH, List.of("repeat returns")));

        ReturnRequest result = serviceWithRisk.updateStatus("1", update);

        assertEquals(72.5, result.getRiskScore());
        assertEquals(RiskBand.HIGH, result.getRiskBand());
        assertEquals(List.of("repeat returns"), result.getRiskFactors());
        verify(fraudRiskServiceClient).score(existing);
    }

    @Test
    void shouldRejectInspectionBeforeReceipt() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        RecordInspectionRequest inspection = new RecordInspectionRequest();
        inspection.setCondition(com.capsule.returnrefund.model.InspectionCondition.GOOD);
        inspection.setDisposition(com.capsule.returnrefund.model.Disposition.RESALE);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.recordInspection("1", inspection));

        assertTrue(exception.getMessage().contains("must be RECEIVED"));
        verify(repository, never()).save(any(ReturnRequest.class));
        verifyNoInteractions(auditTrailService);
    }

    @Test
    void shouldRejectReinspection() {
        existing.setStage(ReturnStage.INSPECTED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        RecordInspectionRequest inspection = new RecordInspectionRequest();
        inspection.setCondition(com.capsule.returnrefund.model.InspectionCondition.GOOD);
        inspection.setDisposition(com.capsule.returnrefund.model.Disposition.RESALE);

        assertThrows(IllegalArgumentException.class, () -> service.recordInspection("1", inspection));
        verify(repository, never()).save(any(ReturnRequest.class));
        verifyNoInteractions(auditTrailService);
    }

    @Test
    void shouldDeleteReturnRequest() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        service.deleteReturnRequest("1");

        verify(repository).delete(existing);
    }

    @Test
    void shouldReturnAllRequests() {
        when(repository.findAll()).thenReturn(List.of(existing));

        List<ReturnRequest> result = service.getAllReturnRequests();

        assertEquals(1, result.size());
    }

    @Test
    void applyRefundCallback_shouldMarkPaidOnSuccess() {
        existing.setStage(ReturnStage.REFUND_APPROVED);
        existing.setRefundStatus(RefundStatus.APPROVED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.capsule.returnrefund.dto.RefundCallbackRequest callback =
                new com.capsule.returnrefund.dto.RefundCallbackRequest();
        callback.setTransactionId("txn-1");
        callback.setIdempotencyKey("idem-1");
        callback.setStatus("SUCCESS");

        ReturnRequest result = service.applyRefundCallback("1", callback);

        assertEquals(ReturnStage.REFUNDED, result.getStage());
        assertEquals(RefundStatus.PAID, result.getRefundStatus());
        verify(auditTrailService).logRefundCallback(any(ReturnRequest.class), eq(ReturnStage.REFUND_APPROVED), eq("SUCCESS"));
        assertEquals(1.0, meterRegistry.get("capsule_refunds_processed_total")
                .tag("outcome", "success").counter().count());
        assertTrue(meterRegistry.get("capsule_refund_processing_duration_seconds").timer().count() >= 1);
    }

    @Test
    void decideRefund_shouldIncrementApprovedCounter() {
        existing.setStage(ReturnStage.INSPECTED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.capsule.returnrefund.dto.RefundDecisionRequest decision =
                new com.capsule.returnrefund.dto.RefundDecisionRequest();
        decision.setDecision("APPROVE");

        ReturnRequest result = service.decideRefund("1", decision);

        assertEquals(ReturnStage.REFUND_APPROVED, result.getStage());
        assertEquals(1.0, meterRegistry.get("capsule_return_requests_total")
                .tag("status", "approved").counter().count());
    }

    @Test
    void decideRefund_shouldIncrementRejectedCounter() {
        existing.setStage(ReturnStage.INSPECTED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.capsule.returnrefund.dto.RefundDecisionRequest decision =
                new com.capsule.returnrefund.dto.RefundDecisionRequest();
        decision.setDecision("REJECT");

        ReturnRequest result = service.decideRefund("1", decision);

        assertEquals(ReturnStage.INSPECTED, result.getStage());
        assertEquals(RefundStatus.FAILED, result.getRefundStatus());
        assertEquals(1.0, meterRegistry.get("capsule_return_requests_total")
                .tag("status", "rejected").counter().count());
    }

    @Test
    void applyRefundCallback_shouldMarkFailedAndIncrementFailedCounter() {
        existing.setStage(ReturnStage.REFUND_APPROVED);
        existing.setRefundStatus(RefundStatus.APPROVED);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        com.capsule.returnrefund.dto.RefundCallbackRequest callback =
                new com.capsule.returnrefund.dto.RefundCallbackRequest();
        callback.setTransactionId("txn-failed");
        callback.setIdempotencyKey("idem-failed");
        callback.setStatus("FAILED");

        ReturnRequest result = service.applyRefundCallback("1", callback);

        assertEquals(RefundStatus.FAILED, result.getRefundStatus());
        assertEquals(1.0, meterRegistry.get("capsule_refunds_processed_total")
                .tag("outcome", "failed").counter().count());
        assertTrue(meterRegistry.get("capsule_refund_processing_duration_seconds").timer().count() >= 1);
    }

    @Test
    void applyRefundCallback_shouldRejectSuccessBeforeRefundApproval() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        com.capsule.returnrefund.dto.RefundCallbackRequest callback =
                new com.capsule.returnrefund.dto.RefundCallbackRequest();
        callback.setTransactionId("txn-unapproved");
        callback.setIdempotencyKey("idem-unapproved");
        callback.setStatus("SUCCESS");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.applyRefundCallback("1", callback));

        assertTrue(exception.getMessage().contains("must be REFUND_APPROVED"));
        verify(repository, never()).save(any(ReturnRequest.class));
        verifyNoInteractions(auditTrailService);
    }

    @Test
    void getOperationsAnalytics_shouldComputeFromLocalReturnsWhenAnalyticsServiceMissing() {
        when(repository.findAll()).thenReturn(List.of(existing));

        Map<String, Object> analytics = service.getOperationsAnalytics();

        assertNotNull(analytics.get("kpis"));
        assertNotNull(analytics.get("ageing"));
        assertNotNull(analytics.get("refundStatus"));
        assertNotNull(analytics.get("recovery"));
    }
}
