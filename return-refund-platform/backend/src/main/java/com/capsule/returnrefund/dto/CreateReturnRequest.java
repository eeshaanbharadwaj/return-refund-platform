package com.capsule.returnrefund.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * DTO (Data Transfer Object) for creating a return request.
 *
 * We use a separate class for the incoming JSON (instead of the entity) so the
 * client can only send the fields we allow — the id, requestedAt and stage are
 * set by the backend, not the customer.
 *
 * The validation annotations (@NotBlank, @NotNull, @Positive) reject bad data
 * automatically before it reaches our service logic.
 */
public class CreateReturnRequest {

    @NotBlank(message = "orderId is required")
    private String orderId;

    @NotBlank(message = "itemId is required")
    private String itemId;

    @NotBlank(message = "itemName is required")
    private String itemName;

    @NotBlank(message = "reason is required")
    private String reason;

    @NotNull(message = "amount is required")
    @Positive(message = "amount must be greater than 0")
    private Double amount;

    // --- Getters and setters ---

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public String getItemId() {
        return itemId;
    }

    public void setItemId(String itemId) {
        this.itemId = itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }
}
