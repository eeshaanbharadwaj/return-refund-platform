package com.capsule.feedback;

import com.capsule.feedback.client.ReturnServiceClient;
import com.capsule.feedback.dto.CreateFeedbackRequest;
import com.capsule.feedback.dto.FeedbackResponse;
import com.capsule.feedback.dto.OperationsDashboardResponse;
import com.capsule.feedback.exception.DuplicateFeedbackException;
import com.capsule.feedback.exception.FeedbackNotFoundException;
import com.capsule.feedback.exception.RefundNotCompletedException;
import com.capsule.feedback.model.CustomerFeedback;
import com.capsule.feedback.repository.CustomerFeedbackRepository;
import com.capsule.feedback.service.CustomerFeedbackService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DuplicateKeyException;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerFeedbackServiceTest {

    @Mock
    private CustomerFeedbackRepository repository;

    @Mock
    private ReturnServiceClient returnServiceClient;

    private MeterRegistry meterRegistry;
    private CustomerFeedbackService feedbackService;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        feedbackService = new CustomerFeedbackService(repository, returnServiceClient, meterRegistry);
    }

    @Test
    void createFeedback_Success() {
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);
        request.setComment("Great service!");
        request.setCustomerEmail("customer@test.com");

        Map<String, Object> returnRequest = new HashMap<>();
        returnRequest.put("stage", "REFUNDED");
        returnRequest.put("refundStatus", "PAID");

        CustomerFeedback savedFeedback = new CustomerFeedback();
        savedFeedback.setId("feedback123");
        savedFeedback.setReturnRequestId("return123");
        savedFeedback.setOrderId("ORD-1001");
        savedFeedback.setItemName("Test Product");
        savedFeedback.setRating(5);
        savedFeedback.setComment("Great service!");
        savedFeedback.setCustomerEmail("customer@test.com");
        savedFeedback.setSubmittedAt(LocalDateTime.now());

        when(repository.existsByReturnRequestId("return123")).thenReturn(false);
        when(returnServiceClient.getReturnRequest("return123")).thenReturn(returnRequest);
        when(repository.save(any(CustomerFeedback.class))).thenReturn(savedFeedback);

        // Act
        FeedbackResponse response = feedbackService.createFeedback(request);

        // Assert
        assertNotNull(response);
        assertEquals("feedback123", response.getId());
        assertEquals("return123", response.getReturnRequestId());
        assertEquals(5, response.getRating());
        assertEquals("Great service!", response.getComment());

        verify(repository).existsByReturnRequestId("return123");
        verify(returnServiceClient).getReturnRequest("return123");
        verify(repository).save(any(CustomerFeedback.class));
        // Rating 5 → bucket "4-5"
        assertEquals(1.0, meterRegistry.get("capsule_feedback_submitted_total")
                .tag("rating_bucket", "4-5").counter().count());
    }

    @Test
    void createFeedback_shouldIncrementLowRatingBucketCounter() {
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return-low");
        request.setOrderId("ORD-LOW");
        request.setItemName("Bad Item");
        request.setRating(2);
        request.setComment("Poor service");

        Map<String, Object> returnRequest = new HashMap<>();
        returnRequest.put("stage", "REFUNDED");
        returnRequest.put("refundStatus", "PAID");

        CustomerFeedback savedFeedback = new CustomerFeedback();
        savedFeedback.setId("fb-low");
        savedFeedback.setReturnRequestId("return-low");
        savedFeedback.setRating(2);
        savedFeedback.setSubmittedAt(LocalDateTime.now());

        when(repository.existsByReturnRequestId("return-low")).thenReturn(false);
        when(returnServiceClient.getReturnRequest("return-low")).thenReturn(returnRequest);
        when(repository.save(any(CustomerFeedback.class))).thenReturn(savedFeedback);

        feedbackService.createFeedback(request);

        // Rating 2 → bucket "1-2"
        assertEquals(1.0, meterRegistry.get("capsule_feedback_submitted_total")
                .tag("rating_bucket", "1-2").counter().count());
    }

    @Test
    void createFeedback_DuplicateFeedback_ThrowsException() {
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);

        when(repository.existsByReturnRequestId("return123")).thenReturn(true);

        // Act & Assert
        assertThrows(DuplicateFeedbackException.class, () -> feedbackService.createFeedback(request));
        verify(repository).existsByReturnRequestId("return123");
        verify(returnServiceClient, never()).getReturnRequest(anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void createFeedback_ConcurrentDuplicateFromMongo_ThrowsDuplicateFeedbackException() {
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);

        Map<String, Object> returnRequest = new HashMap<>();
        returnRequest.put("stage", "REFUNDED");
        returnRequest.put("refundStatus", "PAID");

        when(repository.existsByReturnRequestId("return123")).thenReturn(false);
        when(returnServiceClient.getReturnRequest("return123")).thenReturn(returnRequest);
        when(repository.save(any(CustomerFeedback.class)))
                .thenThrow(new DuplicateKeyException("duplicate returnRequestId"));

        assertThrows(DuplicateFeedbackException.class, () -> feedbackService.createFeedback(request));
        verify(repository).save(any(CustomerFeedback.class));
    }

    @Test
    void createFeedback_RefundNotCompleted_ThrowsException() {
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);

        Map<String, Object> returnRequest = new HashMap<>();
        returnRequest.put("stage", "INSPECTED");
        returnRequest.put("refundStatus", "PENDING");

        when(repository.existsByReturnRequestId("return123")).thenReturn(false);
        when(returnServiceClient.getReturnRequest("return123")).thenReturn(returnRequest);

        // Act & Assert
        assertThrows(RefundNotCompletedException.class, () -> feedbackService.createFeedback(request));
        verify(repository).existsByReturnRequestId("return123");
        verify(returnServiceClient).getReturnRequest("return123");
        verify(repository, never()).save(any());
    }

    @Test
    void createFeedback_ReturnServiceUnavailable_ThrowsDistinctException() {
        // DEF-005 fix verification: a network/upstream failure while calling
        // the backend return-service must now surface as
        // ReturnServiceUnavailableException (mapped to 503), NOT be masked as
        // RefundNotCompletedException (400), so callers can tell the two
        // failure modes apart.
        // Arrange
        CreateFeedbackRequest request = new CreateFeedbackRequest();
        request.setReturnRequestId("return123");
        request.setOrderId("ORD-1001");
        request.setItemName("Test Product");
        request.setRating(5);

        when(repository.existsByReturnRequestId("return123")).thenReturn(false);
        when(returnServiceClient.getReturnRequest("return123"))
                .thenThrow(new RuntimeException("Connection refused"));

        // Act & Assert
        assertThrows(com.capsule.feedback.exception.ReturnServiceUnavailableException.class,
                () -> feedbackService.createFeedback(request));
        verify(repository).existsByReturnRequestId("return123");
        verify(returnServiceClient).getReturnRequest("return123");
        verify(repository, never()).save(any());
    }

    @Test
    void getFeedbackById_Success() {
        // Arrange
        CustomerFeedback feedback = new CustomerFeedback();
        feedback.setId("feedback123");
        feedback.setReturnRequestId("return123");
        feedback.setRating(5);

        when(repository.findById("feedback123")).thenReturn(Optional.of(feedback));

        // Act
        FeedbackResponse response = feedbackService.getFeedbackById("feedback123");

        // Assert
        assertNotNull(response);
        assertEquals("feedback123", response.getId());
        assertEquals(5, response.getRating());
        verify(repository).findById("feedback123");
    }

    @Test
    void getFeedbackById_NotFound_ThrowsException() {
        // Arrange
        when(repository.findById("feedback123")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FeedbackNotFoundException.class, () -> feedbackService.getFeedbackById("feedback123"));
        verify(repository).findById("feedback123");
    }

    @Test
    void getOperationsDashboard_Success() {
        // Arrange
        CustomerFeedback feedback1 = new CustomerFeedback();
        feedback1.setId("f1");
        feedback1.setRating(5);
        feedback1.setComment("Excellent!");
        feedback1.setSubmittedAt(LocalDateTime.now());

        CustomerFeedback feedback2 = new CustomerFeedback();
        feedback2.setId("f2");
        feedback2.setRating(4);
        feedback2.setComment("Good service");
        feedback2.setSubmittedAt(LocalDateTime.now().minusDays(1));

        when(repository.findAll()).thenReturn(Arrays.asList(feedback1, feedback2));

        // Act
        OperationsDashboardResponse response = feedbackService.getOperationsDashboard();

        // Assert
        assertNotNull(response);
        assertEquals(4.5, response.getAverageRating());
        assertEquals(2L, response.getTotalFeedbackCount());
        assertEquals(2, response.getRecentFeedback().size());
        assertNotNull(response.getRatingDistribution());
        assertEquals(2, response.getRecentComments().size());
        verify(repository).findAll();
    }

    @Test
    void getOperationsDashboard_Empty_ReturnsEmptyResponse() {
        // Arrange
        when(repository.findAll()).thenReturn(Arrays.asList());

        // Act
        OperationsDashboardResponse response = feedbackService.getOperationsDashboard();

        // Assert
        assertNotNull(response);
        assertNull(response.getAverageRating());
        assertNull(response.getTotalFeedbackCount());
        assertEquals(0, response.getRecentFeedback().size());
        verify(repository).findAll();
    }

    @Test
    void deleteFeedback_Success() {
        // Arrange
        when(repository.existsById("feedback123")).thenReturn(true);
        doNothing().when(repository).deleteById("feedback123");

        // Act
        feedbackService.deleteFeedback("feedback123");

        // Assert
        verify(repository).existsById("feedback123");
        verify(repository).deleteById("feedback123");
    }

    @Test
    void deleteFeedback_NotFound_ThrowsException() {
        // Arrange
        when(repository.existsById("feedback123")).thenReturn(false);

        // Act & Assert
        assertThrows(FeedbackNotFoundException.class, () -> feedbackService.deleteFeedback("feedback123"));
        verify(repository).existsById("feedback123");
        verify(repository, never()).deleteById(anyString());
    }
}