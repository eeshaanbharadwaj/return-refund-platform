package com.capsule.feedback.exception;

public class RefundNotCompletedException extends RuntimeException {

    public RefundNotCompletedException(String returnRequestId) {
        super("Feedback can only be submitted after refund completion. Return request " + returnRequestId + " is not in REFUNDED status.");
    }
}