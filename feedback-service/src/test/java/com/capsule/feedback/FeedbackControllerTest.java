package com.capsule.feedback;

import com.capsule.feedback.controller.FeedbackController;
import com.capsule.feedback.dto.CreateFeedbackRequest;
import com.capsule.feedback.dto.FeedbackResponse;
import com.capsule.feedback.dto.OperationsDashboardResponse;
import com.capsule.feedback.service.CustomerFeedbackService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FeedbackController.class)
class FeedbackControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CustomerFeedbackService feedbackService;

    @Test
    void createFeedback_Success() throws Exception {
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);
        request.setComment("Great service!");

        FeedbackResponse response = new FeedbackResponse();
        response.setId("feedback123");
        response.setReturnRequestId("return123");
        response.setRating(5);
        response.setComment("Great service!");

        when(feedbackService.createFeedback(any(CreateFeedbackRequest.class))).thenReturn(response);

        // Act & Assert
        mockMvc.perform(post("/api/feedback")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("feedback123"))
                .andExpect(jsonPath("$.returnRequestId").value("return123"))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Great service!"));
    }

    @Test
    void createFeedback_ValidationError_InvalidRating() throws Exception {
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(6); // Invalid: must be 1-5
        request.setComment("Great service!");

        // Act & Assert
        mockMvc.perform(post("/api/feedback")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getFeedbackById_Success() throws Exception {
        // Arrange
        FeedbackResponse response = new FeedbackResponse();
        response.setId("feedback123");
        response.setReturnRequestId("return123");
        response.setRating(5);

        when(feedbackService.getFeedbackById("feedback123")).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get("/api/feedback/feedback123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("feedback123"))
                .andExpect(jsonPath("$.rating").value(5));
    }

    @Test
    void getAllFeedback_Success() throws Exception {
        // Arrange
        FeedbackResponse feedback1 = new FeedbackResponse();
        feedback1.setId("f1");
        feedback1.setRating(5);

        FeedbackResponse feedback2 = new FeedbackResponse();
        feedback2.setId("f2");
        feedback2.setRating(4);

        when(feedbackService.getAllFeedback()).thenReturn(Arrays.asList(feedback1, feedback2));

        // Act & Assert
        mockMvc.perform(get("/api/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void getOperationsDashboard_Success() throws Exception {
        // Arrange
        OperationsDashboardResponse response = new OperationsDashboardResponse();
        response.setAverageRating(4.5);
        response.setTotalFeedbackCount(2L);
        response.setRecentFeedback(Collections.emptyList());

        when(feedbackService.getOperationsDashboard()).thenReturn(response);

        // Act & Assert
        mockMvc.perform(get("/api/feedback/operations/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(4.5))
                .andExpect(jsonPath("$.totalFeedbackCount").value(2));
    }

    @Test
    void deleteFeedback_Success() throws Exception {
        // Act & Assert
        mockMvc.perform(delete("/api/feedback/feedback123"))
                .andExpect(status().isNoContent());
    }
}