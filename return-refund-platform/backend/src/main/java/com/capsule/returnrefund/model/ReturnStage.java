package com.capsule.returnrefund.model;

/**
 * The lifecycle stages a return goes through. These values match the
 * frontend's RETURN_STAGES list exactly so both sides speak the same language.
 */
public enum ReturnStage {
    REQUESTED,
    RECEIVED,
    INSPECTED,
    REFUND_APPROVED,
    REFUNDED
}
