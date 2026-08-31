package com.capsule.returnrefund.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Payload for simulated payment gateway callbacks (FR-20..FR-28 / US-07).
 */
public class RefundCallbackRequest {

    @NotBlank(message = "transactionId is required")
    private String transactionId;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    @NotBlank(message = "status is required (SUCCESS or FAILED)")
    private String status;

    private String providerMessage;

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getProviderMessage() {
        return providerMessage;
    }

    public void setProviderMessage(String providerMessage) {
        this.providerMessage = providerMessage;
    }
}
