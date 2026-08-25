package com.capsule.returnrefund.dto;

import jakarta.validation.constraints.NotBlank;

/** Request body for an analyst refund decision. */
public class RefundDecisionRequest {

    @NotBlank(message = "decision is required")
    private String decision;

    private String rejectionReason;

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }
}
