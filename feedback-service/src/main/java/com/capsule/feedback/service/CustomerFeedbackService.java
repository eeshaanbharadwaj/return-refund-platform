package com.capsule.feedback.service;

import com.capsule.feedback.client.ReturnServiceClient;
import com.capsule.feedback.dto.CreateFeedbackRequest;
import com.capsule.feedback.dto.FeedbackResponse;
import com.capsule.feedback.dto.OperationsDashboardResponse;
import com.capsule.feedback.exception.DuplicateFeedbackException;
import com.capsule.feedback.exception.FeedbackNotFoundException;
import com.capsule.feedback.exception.RefundNotCompletedException;
import com.capsule.feedback.exception.ReturnServiceUnavailableException;
import com.capsule.feedback.model.CustomerFeedback;
import com.capsule.feedback.repository.CustomerFeedbackRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.dao.DuplicateKeyException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CustomerFeedbackService {

    private static final Logger log = LoggerFactory.getLogger(CustomerFeedbackService.class);

    private final CustomerFeedbackRepository repository;
    private final ReturnServiceClient returnServiceClient;
    private final MeterRegistry meterRegistry;

    @Autowired
    public CustomerFeedbackService(CustomerFeedbackRepository repository,
                                   ReturnServiceClient returnServiceClient,
                                   MeterRegistry meterRegistry) {
        this.repository = repository;
        this.returnServiceClient = returnServiceClient;
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public CustomerFeedbackService(CustomerFeedbackRepository repository,
                                   ReturnServiceClient returnServiceClient) {
        this(repository, returnServiceClient, new SimpleMeterRegistry());
    }

    /**
     * Safe metric recording helper — a metrics failure must never break the business request.
     */
    private void recordMetricSafely(Runnable runnable) {
        try {
            runnable.run();
        } catch (Exception ex) {
            log.warn("Failed to record metric: {}", ex.getMessage());
        }
    }

    /**
     * Maps a 1–5 star rating to a labelled bucket for the Prometheus counter tag.
     * Buckets: "1-2" (negative), "3" (neutral), "4-5" (positive).
     */
    private String toRatingBucket(int rating) {
        if (rating <= 2) return "1-2";
        if (rating == 3) return "3";
        return "4-5";
    }

    /**
     * Creates a new customer feedback entry after validating business preconditions.
     * - Rejects duplicates for the same returnRequestId (409 via DuplicateFeedbackException).
     * - Verifies the associated return is REFUNDED and PAID before accepting feedback
     *   (RefundNotCompletedException on violation; ReturnServiceUnavailableException on upstream failure).
     *
     * @param request input payload from the API layer (validated there)
     * @return persisted FeedbackResponse DTO
     */
    public FeedbackResponse createFeedback(CreateFeedbackRequest request) {
        // Check if feedback already exists for this return request
        if (repository.existsByReturnRequestId(request.getReturnRequestId())) {
            throw new DuplicateFeedbackException(request.getReturnRequestId());
        }

        // Validate that the refund is completed before allowing feedback
        validateRefundCompleted(request.getReturnRequestId());

        CustomerFeedback feedback = new CustomerFeedback();
        feedback.setReturnRequestId(request.getReturnRequestId());
        feedback.setOrderId(request.getOrderId());
        feedback.setItemName(request.getItemName());
        feedback.setRating(request.getRating());
        feedback.setComment(request.getComment());
        feedback.setCustomerEmail(request.getCustomerEmail() != null ? 
            request.getCustomerEmail() : "customer+" + request.getOrderId() + "@capsule.local");
        feedback.setSubmittedAt(LocalDateTime.now());

        CustomerFeedback saved;
        try {
            saved = repository.save(feedback);
        } catch (DuplicateKeyException ex) {
            throw new DuplicateFeedbackException(request.getReturnRequestId());
        }
        log.info("Feedback created for return request: {}", request.getReturnRequestId());

        String ratingBucket = toRatingBucket(saved.getRating());
        recordMetricSafely(() -> meterRegistry.counter("capsule_feedback_submitted_total",
                "rating_bucket", ratingBucket).increment());

        return toResponse(saved);
    }

    public FeedbackResponse getFeedbackById(String id) {
        CustomerFeedback feedback = repository.findById(id)
                .orElseThrow(() -> new FeedbackNotFoundException(id));
        return toResponse(feedback);
    }

    /**
     * Looks up feedback by the associated return request identifier.
     *
     * @param returnRequestId the return request id
     * @return FeedbackResponse for the given return request
     * @throws FeedbackNotFoundException when not present in the repository
     */
    public FeedbackResponse getFeedbackByReturnRequestId(String returnRequestId) {
        CustomerFeedback feedback = repository.findByReturnRequestId(returnRequestId)
                .orElseThrow(() -> new FeedbackNotFoundException(returnRequestId));
        return toResponse(feedback);
    }

    public List<FeedbackResponse> getAllFeedback() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /**
     * Builds operational analytics for feedback consumers (average rating,
     * distribution, recent feedback/comments). Returns empty-safe collections
     * when there is no data yet to avoid null-handling in callers.
     *
     * @return OperationsDashboardResponse with aggregate metrics
     */
    public OperationsDashboardResponse getOperationsDashboard() {
        List<CustomerFeedback> allFeedback = repository.findAll();

        if (allFeedback.isEmpty()) {
            // DEF-001 fix: return empty-safe collections instead of nulls so callers
            // (including this service's own consumers) can safely call .size() etc.
            // averageRating/totalFeedbackCount intentionally remain null to signal
            // "no data yet" without forcing a misleading 0.0/0 value.
            OperationsDashboardResponse emptyResponse = new OperationsDashboardResponse();
            emptyResponse.setRecentFeedback(new ArrayList<>());
            emptyResponse.setRatingDistribution(new HashMap<>());
            emptyResponse.setRecentComments(new ArrayList<>());
            return emptyResponse;
        }

        // Calculate average rating
        double averageRating = allFeedback.stream()
                .mapToInt(CustomerFeedback::getRating)
                .average()
                .orElse(0.0);

        // Rating distribution
        Map<Integer, Long> ratingDistribution = allFeedback.stream()
                .collect(Collectors.groupingBy(
                    CustomerFeedback::getRating,
                    Collectors.counting()
                ));

        // Recent feedback (last 10)
        List<FeedbackResponse> recentFeedback = allFeedback.stream()
                .sorted((f1, f2) -> f2.getSubmittedAt().compareTo(f1.getSubmittedAt()))
                .limit(10)
                .map(this::toResponse)
                .collect(Collectors.toList());

        // Recent comments (last 5 with comments)
        List<String> recentComments = allFeedback.stream()
                .filter(f -> f.getComment() != null && !f.getComment().trim().isEmpty())
                .sorted((f1, f2) -> f2.getSubmittedAt().compareTo(f1.getSubmittedAt()))
                .limit(5)
                .map(CustomerFeedback::getComment)
                .collect(Collectors.toList());

        OperationsDashboardResponse response = new OperationsDashboardResponse();
        response.setAverageRating(Math.round(averageRating * 10.0) / 10.0); // Round to 1 decimal
        response.setTotalFeedbackCount((long) allFeedback.size());
        response.setRecentFeedback(recentFeedback);
        response.setRatingDistribution(ratingDistribution);
        response.setRecentComments(recentComments);

        return response;
    }

    public void deleteFeedback(String id) {
        if (!repository.existsById(id)) {
            throw new FeedbackNotFoundException(id);
        }
        repository.deleteById(id);
        log.info("Feedback deleted with id: {}", id);
    }

    private void validateRefundCompleted(String returnRequestId) {
        Map<String, Object> returnRequest;
        try {
            returnRequest = returnServiceClient.getReturnRequest(returnRequestId);
        } catch (Exception e) {
            // DEF-005 fix: a network/upstream failure while calling the backend
            // return-service is NOT the same thing as "the refund is genuinely
            // not complete" - surface it as a distinct 503 instead of masking
            // it as a 400 RefundNotCompletedException.
            log.error("Return service unavailable while validating refund completion for return request: {}", returnRequestId, e);
            throw new ReturnServiceUnavailableException(returnRequestId, e);
        }

        if (returnRequest == null) {
            throw new RefundNotCompletedException(returnRequestId);
        }

        String stage = (String) returnRequest.get("stage");
        String refundStatus = (String) returnRequest.get("refundStatus");

        // Allow feedback only when stage is REFUNDED and refundStatus is PAID
        if (!"REFUNDED".equals(stage) || !"PAID".equals(refundStatus)) {
            throw new RefundNotCompletedException(returnRequestId);
        }
    }

    private FeedbackResponse toResponse(CustomerFeedback feedback) {
        FeedbackResponse response = new FeedbackResponse();
        response.setId(feedback.getId());
        response.setReturnRequestId(feedback.getReturnRequestId());
        response.setOrderId(feedback.getOrderId());
        response.setItemName(feedback.getItemName());
        response.setRating(feedback.getRating());
        response.setComment(feedback.getComment());
        response.setCustomerEmail(feedback.getCustomerEmail());
        response.setSubmittedAt(feedback.getSubmittedAt());
        return response;
    }
}
