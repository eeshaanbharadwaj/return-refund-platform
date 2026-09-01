package com.capsule.feedback.dto;

import java.util.List;
import java.util.Map;

public class OperationsDashboardResponse {

    private Double averageRating;
    private Long totalFeedbackCount;
    private List<FeedbackResponse> recentFeedback;
    private Map<Integer, Long> ratingDistribution;
    private List<String> recentComments;

    public OperationsDashboardResponse() {
    }

    public Double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(Double averageRating) {
        this.averageRating = averageRating;
    }

    public Long getTotalFeedbackCount() {
        return totalFeedbackCount;
    }

    public void setTotalFeedbackCount(Long totalFeedbackCount) {
        this.totalFeedbackCount = totalFeedbackCount;
    }

    public List<FeedbackResponse> getRecentFeedback() {
        return recentFeedback;
    }

    public void setRecentFeedback(List<FeedbackResponse> recentFeedback) {
        this.recentFeedback = recentFeedback;
    }

    public Map<Integer, Long> getRatingDistribution() {
        return ratingDistribution;
    }

    public void setRatingDistribution(Map<Integer, Long> ratingDistribution) {
        this.ratingDistribution = ratingDistribution;
    }

    public List<String> getRecentComments() {
        return recentComments;
    }

    public void setRecentComments(List<String> recentComments) {
        this.recentComments = recentComments;
    }
}