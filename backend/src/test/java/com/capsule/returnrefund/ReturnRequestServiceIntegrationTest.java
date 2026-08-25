package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.dto.UpdateStatusRequest;
import com.capsule.returnrefund.exception.ReturnNotFoundException;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.repository.ReturnRequestRepository;
import com.capsule.returnrefund.service.ReturnRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Integration tests boot the full Spring application context and use the real service + MongoDB repository.
// These tests validate that the application wiring and persistence layer work together correctly.
@SpringBootTest
class ReturnRequestServiceIntegrationTest {

    // Spring injects the real service bean from the application context.
    @Autowired
    private ReturnRequestService service;

    // The repository is also a real Spring Data MongoDB repository connected to the app context.
    @Autowired
    private ReturnRequestRepository repository;

    @Test
    void createReturnRequest_shouldPersistAndLoadSuccessfully() {
        // Build a realistic create-request payload so the service can persist a full document.
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-INTEG-" + System.currentTimeMillis());
        request.setItemId("ITEM-INTEG-" + System.currentTimeMillis());
        request.setItemName("Bluetooth Speaker");
        request.setReason("damaged");
        request.setAmount(89.50);

        // This calls the real create method, which saves the record and assigns defaults.
        ReturnRequest created = service.createReturnRequest(request);

        // Assert that MongoDB generated an ID and the record was saved successfully.
        assertNotNull(created.getId());

        // Load the same record back from the repository to verify persistence works.
        ReturnRequest loaded = service.getReturnRequestById(created.getId());
        assertEquals(created.getId(), loaded.getId());
        assertEquals("Bluetooth Speaker", loaded.getItemName());
        assertEquals(ReturnStage.REQUESTED, loaded.getStage());
    }







    //Integration Testing
    @Test
    void updateStatus_shouldFailForUnknownRequest() {
        // Create an update request for a nonexistent ID to verify business error handling.
        UpdateStatusRequest request = new UpdateStatusRequest();
        request.setStage(ReturnStage.RECEIVED);

        // The service should reject this with a not-found exception instead of silently creating data.
        assertThrows(ReturnNotFoundException.class,
                () -> service.updateStatus("missing-request-id", request));
    }
}
