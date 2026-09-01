package com.capsule.feedback.exception;

public class DuplicateFeedbackException extends RuntimeException {

    public DuplicateFeedbackException(String returnRequestId) {
        super("Feedback has already been submitted for return request: " + returnRequestId);
    }
}