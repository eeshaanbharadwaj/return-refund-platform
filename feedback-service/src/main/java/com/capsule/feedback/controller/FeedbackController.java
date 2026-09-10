package com.capsule.feedback.controller;

import com.capsule.feedback.dto.CreateFeedbackRequest;
import com.capsule.feedback.dto.FeedbackResponse;
import com.capsule.feedback.dto.OperationsDashboardResponse;
import com.capsule.feedback.service.CustomerFeedbackService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Customer Feedback workflows.
 *
 * Base path: /api/feedback
 * CORS: allows local React dev server (Vite) on http://localhost:5173 during development.
 * Thin controller delegating business logic to CustomerFeedbackService.
 */
@RestController
@RequestMapping("/api/feedback")
@CrossOrigin(origins = "http://localhost:5173")
public class FeedbackController {

    private final CustomerFeedbackService feedbackService;

    public FeedbackController(CustomerFeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    /**
     * POST /api/feedback
     * Create a new feedback entry.
     * - Validates request body (@Valid) and returns 201 Created with persisted feedback.
     */
    @PostMapping
    public ResponseEntity<FeedbackResponse> createFeedback(@Valid @RequestBody CreateFeedbackRequest request) {
        FeedbackResponse created = feedbackService.createFeedback(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * GET /api/feedback/{id}
     * Retrieve feedback by its identifier (404 if not found, via global handler).
     */
    @GetMapping("/{id}")
    public FeedbackResponse getFeedbackById(@PathVariable String id) {
        return feedbackService.getFeedbackById(id);
    }

    /**
     * GET /api/feedback/return/{returnRequestId}
     * Retrieve feedback linked to a return request id.
     */
    @GetMapping("/return/{returnRequestId}")
    public FeedbackResponse getFeedbackByReturnRequestId(@PathVariable String returnRequestId) {
        return feedbackService.getFeedbackByReturnRequestId(returnRequestId);
    }

    /**
     * GET /api/feedback
     * List all feedback entries.
     */
    @GetMapping
    public List<FeedbackResponse> getAllFeedback() {
        return feedbackService.getAllFeedback();
    }

    /**
     * GET /api/feedback/operations/dashboard
     * Returns operational analytics for feedback.
     */
    @GetMapping("/operations/dashboard")
    public OperationsDashboardResponse getOperationsDashboard() {
        return feedbackService.getOperationsDashboard();
    }

    /**
     * DELETE /api/feedback/{id}
     * Delete a feedback entry (204 No Content on success).
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFeedback(@PathVariable String id) {
        feedbackService.deleteFeedback(id);
        return ResponseEntity.noContent().build();
    }
}