package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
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
