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

@RestController
@RequestMapping("/api/feedback")
@CrossOrigin(origins = "http://localhost:5173")
public class FeedbackController {

    private final CustomerFeedbackService feedbackService;

    public FeedbackController(CustomerFeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public ResponseEntity<FeedbackResponse> createFeedback(@Valid @RequestBody CreateFeedbackRequest request) {
        FeedbackResponse created = feedbackService.createFeedback(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public FeedbackResponse getFeedbackById(@PathVariable String id) {
        return feedbackService.getFeedbackById(id);
    }

    @GetMapping("/return/{returnRequestId}")
    public FeedbackResponse getFeedbackByReturnRequestId(@PathVariable String returnRequestId) {
        return feedbackService.getFeedbackByReturnRequestId(returnRequestId);
    }

    @GetMapping
    public List<FeedbackResponse> getAllFeedback() {
        return feedbackService.getAllFeedback();
    }

    @GetMapping("/operations/dashboard")
    public OperationsDashboardResponse getOperationsDashboard() {
        return feedbackService.getOperationsDashboard();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFeedback(@PathVariable String id) {
        feedbackService.deleteFeedback(id);
        return ResponseEntity.noContent().build();
    }
}