package com.capsule.returnrefund.exception;

/**
 * Thrown when we look up a return request by id and it does not exist.
 * A global handler (GlobalExceptionHandler) turns this into a 404 response.
 */
public class ReturnNotFoundException extends RuntimeException {

    public ReturnNotFoundException(String id) {
        super("Return request not found with id: " + id);
    }
}
