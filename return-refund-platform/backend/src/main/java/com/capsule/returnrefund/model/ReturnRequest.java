package com.capsule.returnrefund.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * ReturnRequest is our JPA entity — it maps directly to a database table.
 * Each field below becomes a column in the "return_request" table.
 *
 * The field names mirror what the React frontend expects (orderId, itemName,
 * reason, requestedAt, stage, amount) so the JSON contract lines up.
 */
@Entity
@Table(name = "return_request")
public class ReturnRequest {

    /** Primary key. Auto-incremented by the database. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The order this return belongs to (e.g. "ORD-1001"). */
    private String orderId;

    /** The specific item being returned (e.g. "ITEM-1"). */
    private String itemId;

    /** Human-readable item name shown in the UI. */
    private String itemName;

    /** Why the customer is returning the item (e.g. "defective"). */
    private String reason;

    /** Date the return was requested. */
    private LocalDate requestedAt;

    /** Current lifecycle stage. Stored as text (REQUESTED, RECEIVED, ...). */
    @Enumerated(EnumType.STRING)
    private ReturnStage stage;

    /** Refund amount in USD. */
    private Double amount;

    /** JPA requires a no-argument constructor. */
    public ReturnRequest() {
    }

    // --- Getters and setters (JPA + Jackson use these to read/write the object) ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public LocalDate getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDate requestedAt) {
        this.requestedAt = requestedAt;
    }

    public ReturnStage getStage() {
        return stage;
    }

    public void setStage(ReturnStage stage) {
        this.stage = stage;
    }

    public Double getAmount() {
        return amount;
    }

    public void setAmount(Double amount) {
        this.amount = amount;
    }
}
