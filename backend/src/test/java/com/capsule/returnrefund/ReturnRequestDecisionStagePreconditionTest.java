package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.RefundDecisionRequest;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import com.capsule.returnrefund.service.ReturnAuditTrailService;
import com.capsule.returnrefund.service.ReturnRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regression test for the TC-024 / DEF-003 residual gap fix: the
 * {@code PUT /{id}/decision} endpoint (backed by
 * {@link ReturnRequestService#decideRefund}) now requires the return to be
 * in {@link ReturnStage#INSPECTED} before an APPROVE/REJECT decision can be
 * applied.
 */
@ExtendWith(MockitoExtension.class)
class ReturnRequestDecisionStagePreconditionTest {

    @Mock
    private ReturnRequestRepository repository;

    @Mock
    private ReturnAuditTrailService auditTrailService;

    @InjectMocks
    private ReturnRequestService service;

    private ReturnRequest existing;

    @BeforeEach
    void setUp() {
        existing = new ReturnRequest();
        existing.setId("1");
        existing.setOrderId("ORD-1001");
        existing.setItemId("ITEM-1");
        existing.setItemName("Wireless Headphones");
        existing.setReason("defective");
        existing.setAmount(59.99);
        existing.setRequestedAt(LocalDate.now());
    }

    @Test
    void decideRefund_rejectsApprovalWhenStageIsStillRequested() {
        existing.setStage(ReturnStage.REQUESTED);
        existing.setRefundStatus(RefundStatus.PENDING);
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        RefundDecisionRequest approve = new RefundDecisionRequest();
        approve.setDecision("APPROVE");

        // FIX EVIDENCE: approving a return that has never been inspected is
        // now rejected, instead of silently jumping straight to REFUND_APPROVED.
        assertThrows(IllegalArgumentException.class, () -> service.decideRefund("1", approve));
        verify(repository, never()).save(any(ReturnRequest.class));
    }

    @Test
    void decideRefund_rejectsApprovalWhenStageIsReceivedButNotInspected() {
        existing.setStage(ReturnStage.RECEIVED);
        existing.setRefundStatus(RefundStatus.PENDING);
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        RefundDecisionRequest approve = new RefundDecisionRequest();
        approve.setDecision("APPROVE");

        assertThrows(IllegalArgumentException.class, () -> service.decideRefund("1", approve));
        verify(repository, never()).save(any(ReturnRequest.class));
    }

    @Test
    void decideRefund_allowsApprovalWhenStageIsInspected() {
        existing.setStage(ReturnStage.INSPECTED);
        existing.setRefundStatus(RefundStatus.PENDING);
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundDecisionRequest approve = new RefundDecisionRequest();
        approve.setDecision("APPROVE");

        ReturnRequest result = service.decideRefund("1", approve);

        assertEquals(ReturnStage.REFUND_APPROVED, result.getStage());
        verify(repository, times(1)).save(any(ReturnRequest.class));
    }
}
