package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.UpdateStatusRequest;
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
 * Regression test for the stage-transition guard fix (DEF-003, tracked in
 * docs/Testing.md). Originally this test proved that
 * {@link ReturnRequestService#updateStatus} accepted ANY target
 * {@link ReturnStage} regardless of current stage. Now that a strict,
 * single-step forward-only transition guard has been added, this test
 * asserts the corrected (rejecting) behavior and guards against regression.
 */
@ExtendWith(MockitoExtension.class)
class ReturnRequestStageTransitionGuardTest {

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
        existing.setStage(ReturnStage.REQUESTED);
        existing.setRefundStatus(RefundStatus.PENDING);
    }

    @Test
    void updateStatus_rejectsIllegalJumpFromRequestedDirectlyToRefunded() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        UpdateStatusRequest illegalJump = new UpdateStatusRequest();
        illegalJump.setStage(ReturnStage.REFUNDED);

        // FIX EVIDENCE: a return still in REQUESTED (never received, inspected,
        // or refund-decisioned) is now rejected when jumping straight to
        // REFUNDED, instead of silently succeeding.
        assertThrows(IllegalArgumentException.class, () -> service.updateStatus("1", illegalJump));
        verify(repository, never()).save(any(ReturnRequest.class));
    }

    @Test
    void updateStatus_rejectsBackwardTransitionFromRefundedToRequested() {
        existing.setStage(ReturnStage.REFUNDED);
        existing.setRefundStatus(RefundStatus.PAID);
        when(repository.findById("1")).thenReturn(Optional.of(existing));

        UpdateStatusRequest illegalBackward = new UpdateStatusRequest();
        illegalBackward.setStage(ReturnStage.REQUESTED);

        // FIX EVIDENCE: a fully REFUNDED (paid) return can no longer be moved
        // backward to REQUESTED.
        assertThrows(IllegalArgumentException.class, () -> service.updateStatus("1", illegalBackward));
        verify(repository, never()).save(any(ReturnRequest.class));
    }

    @Test
    void updateStatus_allowsLegalSingleStepForwardTransition() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateStatusRequest legalStep = new UpdateStatusRequest();
        legalStep.setStage(ReturnStage.RECEIVED);

        ReturnRequest result = service.updateStatus("1", legalStep);

        assertEquals(ReturnStage.RECEIVED, result.getStage());
        verify(repository, times(1)).save(any(ReturnRequest.class));
    }

    @Test
    void updateStatus_allowsSettingSameStageAsNoOp() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateStatusRequest sameStage = new UpdateStatusRequest();
        sameStage.setStage(ReturnStage.REQUESTED);

        ReturnRequest result = service.updateStatus("1", sameStage);

        assertEquals(ReturnStage.REQUESTED, result.getStage());
        verify(repository, times(1)).save(any(ReturnRequest.class));
    }
}
