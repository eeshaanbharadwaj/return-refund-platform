package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.RefundCallbackRequest;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regression test for the refund-callback idempotency fix (DEF-002, tracked
 * in docs/Testing.md). Originally this test proved the ABSENCE of
 * de-duplication; now that {@link ReturnRequestService#applyRefundCallback}
 * has been fixed to short-circuit on a repeated {@code idempotencyKey}, this
 * test asserts the corrected behavior and guards against future regression.
 */
@ExtendWith(MockitoExtension.class)
class ReturnRequestRefundIdempotencyTest {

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
        existing.setStage(ReturnStage.REFUND_APPROVED);
        existing.setRefundStatus(RefundStatus.APPROVED);
    }

    @Test
    void applyRefundCallback_repeatedWithSameIdempotencyKey_isDeduplicated() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundCallbackRequest callback = new RefundCallbackRequest();
        callback.setTransactionId("txn-DUPLICATE-1");
        callback.setIdempotencyKey("idem-DUPLICATE-1");
        callback.setStatus("SUCCESS");

        // First delivery of the payment-gateway callback: processed normally.
        ReturnRequest firstResult = service.applyRefundCallback("1", callback);
        assertEquals(ReturnStage.REFUNDED, firstResult.getStage());
        assertEquals(RefundStatus.PAID, firstResult.getRefundStatus());

        // Second delivery with the IDENTICAL idempotencyKey (e.g. a gateway
        // retry or duplicate webhook) must now be a safe no-op: the fixed
        // service short-circuits and returns current state without a second
        // save or a second audit log entry.
        ReturnRequest secondResult = service.applyRefundCallback("1", callback);
        assertEquals(ReturnStage.REFUNDED, secondResult.getStage());
        assertEquals(RefundStatus.PAID, secondResult.getRefundStatus());

        // FIX EVIDENCE: repository.save() and auditTrailService.logRefundCallback()
        // are each invoked exactly ONCE, confirming the duplicate callback was
        // de-duplicated instead of being reprocessed.
        verify(repository, times(1)).save(any(ReturnRequest.class));
        verify(auditTrailService, times(1)).logRefundCallback(any(ReturnRequest.class), any(), any());
    }

    @Test
    void applyRefundCallback_differentIdempotencyKeys_afterPaymentAreRejected() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundCallbackRequest first = new RefundCallbackRequest();
        first.setTransactionId("txn-1");
        first.setIdempotencyKey("idem-1");
        first.setStatus("SUCCESS");
        service.applyRefundCallback("1", first);

        // A different key cannot create a second payment after the return is
        // already REFUNDED; the lifecycle guard prevents a duplicate payout.
        RefundCallbackRequest second = new RefundCallbackRequest();
        second.setTransactionId("txn-2");
        second.setIdempotencyKey("idem-2");
        second.setStatus("SUCCESS");
        assertThrows(IllegalArgumentException.class, () -> service.applyRefundCallback("1", second));

        verify(repository, times(1)).save(any(ReturnRequest.class));
        verify(auditTrailService, times(1)).logRefundCallback(any(ReturnRequest.class), any(), any());
    }

    @Test
    void applyRefundCallback_sameIdempotencyKeyWithConflictingStatusIsRejected() {
        when(repository.findById("1")).thenReturn(Optional.of(existing));
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RefundCallbackRequest success = new RefundCallbackRequest();
        success.setTransactionId("txn-conflict");
        success.setIdempotencyKey("idem-conflict");
        success.setStatus("SUCCESS");
        service.applyRefundCallback("1", success);

        RefundCallbackRequest conflictingFailure = new RefundCallbackRequest();
        conflictingFailure.setTransactionId("txn-conflict");
        conflictingFailure.setIdempotencyKey("idem-conflict");
        conflictingFailure.setStatus("FAILED");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.applyRefundCallback("1", conflictingFailure));

        assertTrue(exception.getMessage().contains("Conflicting refund callback"));
        verify(repository, times(1)).save(any(ReturnRequest.class));
        verify(auditTrailService, times(1)).logRefundCallback(any(ReturnRequest.class), any(), any());
    }
}
