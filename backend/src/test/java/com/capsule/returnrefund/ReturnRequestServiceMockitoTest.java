package com.capsule.returnrefund;

import com.capsule.returnrefund.client.NotificationServiceClient;
import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import com.capsule.returnrefund.service.ReturnAuditTrailService;
import com.capsule.returnrefund.service.ReturnRequestService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Unit tests check the service behavior in isolation by mocking repository and audit dependencies.
// This keeps the tests fast and focused on business logic instead of database behavior.
@ExtendWith(MockitoExtension.class)
class ReturnRequestServiceMockitoTest {

    // Mockito creates fake repository and audit service objects.
    @Mock
    private ReturnRequestRepository repository;

    @Mock
    private ReturnAuditTrailService auditTrailService;

    // @InjectMocks wires the mocked dependencies into the real service class.
    @InjectMocks
    private ReturnRequestService service;

    @Test
    void createReturnRequest_shouldSaveAndSetRequestedStage() {
        // Create a valid input DTO to simulate a new return request from the client.
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-9001");
        request.setItemId("ITEM-9001");
        request.setItemName("Noise Cancelling Headphones");
        request.setReason("defective");
        request.setAmount(149.99);

        // Mock the repository save method so it behaves like a database save and assigns an ID.
        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> {
            ReturnRequest saved = invocation.getArgument(0);
            saved.setId("RT-001");
            return saved;
        });

        // Call the real service method under test.
        ReturnRequest created = service.createReturnRequest(request);

        // Assert the returned entity has the expected values and lifecycle defaults.
        assertNotNull(created);
        assertEquals("RT-001", created.getId());
        assertEquals("ORD-9001", created.getOrderId());
        assertEquals(ReturnStage.REQUESTED, created.getStage());
        assertEquals(RefundStatus.PENDING, created.getRefundStatus());
        assertEquals(LocalDate.now(), created.getRequestedAt());

        // Ensure the service also logs the audit event after creating the record.
        verify(auditTrailService).logCreated(created);
    }



    @Test
    void getReturnRequestById_shouldThrowWhenNotFound() {
        // Simulate a missing database row by returning Optional.empty().
        when(repository.findById("missing-id")).thenReturn(Optional.empty());

        // The service should translate a missing row into a domain-specific not found exception.
        assertThrows(ReturnNotFoundException.class, () -> service.getReturnRequestById("missing-id"));
    }

    @Test
    void createReturnRequest_shouldNotPropagateWhenNotificationDispatchFails() {
        // Regression test for the dispatchNotification() empty-catch fix:
        // a failure raised while notifying the customer (e.g. the
        // notification-service client throwing synchronously) must never
        // fail the primary create-return-request operation. The return
        // request should still be created and returned successfully.
        NotificationServiceClient notificationServiceClient = org.mockito.Mockito.mock(NotificationServiceClient.class);
        doThrow(new RuntimeException("boom"))
                .when(notificationServiceClient)
                .sendNotification(anyString(), anyString(), anyString(), anyString(), anyMap());

        ReturnRequestService serviceWithNotifications = new ReturnRequestService(
                repository, auditTrailService, Optional.of(notificationServiceClient));

        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-9002");
        request.setItemId("ITEM-9002");
        request.setItemName("Bluetooth Speaker");
        request.setReason("defective");
        request.setAmount(79.99);

        when(repository.save(any(ReturnRequest.class))).thenAnswer(invocation -> {
            ReturnRequest saved = invocation.getArgument(0);
            saved.setId("RT-002");
            return saved;
        });

        ReturnRequest created = assertDoesNotThrow(
                () -> serviceWithNotifications.createReturnRequest(request));

        assertNotNull(created);
        assertEquals("RT-002", created.getId());
    }
}
