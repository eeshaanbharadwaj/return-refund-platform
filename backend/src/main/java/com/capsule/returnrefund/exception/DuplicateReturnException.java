package com.capsule.returnrefund.exception;

/**
 * Thrown when attempting to create a return request for an order item that already
 * has an active return lifecycle in progress (FR-03 / BR-101).
 */
public class DuplicateReturnException extends RuntimeException {
    public DuplicateReturnException(String orderId, String itemId) {
        super("An active return request already exists for order '" + orderId + "' and item '" + itemId + "'.");
    }
}
