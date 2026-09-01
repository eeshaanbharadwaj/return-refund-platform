package com.capsule.feedback.exception;

public class FeedbackNotFoundException extends RuntimeException {

    public FeedbackNotFoundException(String id) {
        super("Feedback not found with id: " + id);
    }

    public FeedbackNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}