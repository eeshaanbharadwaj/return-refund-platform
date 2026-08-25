package com.capsule.returnrefund;

import com.capsule.returnrefund.dto.CreateReturnRequest;
import com.capsule.returnrefund.exception.GlobalExceptionHandler;
import com.capsule.returnrefund.model.RefundStatus;
import com.capsule.returnrefund.model.ReturnRequest;
import com.capsule.returnrefund.model.ReturnStage;
import com.capsule.returnrefund.service.ReturnRequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// API tests use MockMvc to exercise the HTTP layer without starting the full server.
// These tests validate controller routing, request validation, and JSON responses.
@WebMvcTest(controllers = com.capsule.returnrefund.controller.ReturnRequestController.class)
@Import(GlobalExceptionHandler.class)
class ReturnRequestControllerApiTest {

    // MockMvc lets us send HTTP requests directly to Spring MVC controllers.
    @Autowired
    private MockMvc mockMvc;

    // ObjectMapper converts Java objects to JSON for request payloads.
    @Autowired
    private ObjectMapper objectMapper;

    // MockBean replaces the real service layer so the test stays focused on API behavior.
    @MockBean
    private ReturnRequestService service;

    @Test
    void createEndpoint_shouldReturnCreatedForValidRequest() throws Exception {
        // Build the object that the service would return after a successful create operation.
        ReturnRequest saved = new ReturnRequest();
        saved.setId("api-123");
        saved.setOrderId("ORD-API-1");
        saved.setItemId("ITEM-API-1");
        saved.setItemName("Smartwatch");
        saved.setReason("wrong_size");
        saved.setAmount(199.00);
        saved.setRequestedAt(LocalDate.now());
        saved.setStage(ReturnStage.REQUESTED);
        saved.setRefundStatus(RefundStatus.PENDING);

        // Mock the service call to return the saved entity when the controller invokes it.
        when(service.createReturnRequest(any(CreateReturnRequest.class))).thenReturn(saved);

        // Create a valid request payload representing a customer submission.
        CreateReturnRequest request = new CreateReturnRequest();
        request.setOrderId("ORD-API-1");
        request.setItemId("ITEM-API-1");
        request.setItemName("Smartwatch");
        request.setReason("wrong_size");
        request.setAmount(199.00);

        // Send an HTTP POST to /api/returns and assert that the endpoint responds with 201 Created.
        mockMvc.perform(post("/api/returns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("api-123"))
                .andExpect(jsonPath("$.orderId").value("ORD-API-1"))
                .andExpect(jsonPath("$.stage").value("REQUESTED"));
    }

    @Test
    void createEndpoint_shouldRejectInvalidRequest() throws Exception {
        // Build intentionally invalid JSON to trigger validation errors in the controller.
        String invalidJson = """
                {
                  "orderId": "",
                  "itemId": "",
                  "itemName": "",
                  "reason": "",
                  "amount": -10
                }
                """;







    //API Testing
        // The validation layer should reject the request with 400 Bad Request.
        mockMvc.perform(post("/api/returns")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages").exists());
    }
}
