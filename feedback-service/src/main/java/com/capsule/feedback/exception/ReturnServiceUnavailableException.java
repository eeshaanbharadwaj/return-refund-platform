package com.capsule.feedback.exception;

/**
 * DEF-005 fix: raised when the upstream backend return-service could not be
 * reached or failed unexpectedly while validating refund completion. Kept
 * distinct from {@link RefundNotCompletedException} (a legitimate business
 * rule failure) so API consumers and operators can tell "the refund genuinely
 * isn't complete yet" (400) apart from "we could not verify that right now"
 * (503) instead of both being masked as the same 400 response.
 */
public class ReturnServiceUnavailableException extends RuntimeException {

    public ReturnServiceUnavailableException(String returnRequestId, Throwable cause) {
        super("Unable to verify refund status for return request " + returnRequestId
                + " because the return service is unavailable.", cause);
    }
}
