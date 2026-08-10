-- ---------------------------------------------------------------------------
-- Database schema for the Return & Refund Platform
-- ---------------------------------------------------------------------------
-- Spring Boot automatically runs this file at startup (schema.sql).
-- It creates the table that the ReturnRequest JPA entity maps to.
-- Columns here match the fields in ReturnRequest.java one-to-one.
-- ---------------------------------------------------------------------------

-- Drop the table first so a restart always starts from a clean, known state.
DROP TABLE IF EXISTS return_request;

-- Main table that stores every return request.
CREATE TABLE return_request (
    -- Primary key, auto-incremented by the database.
    id            BIGINT       AUTO_INCREMENT PRIMARY KEY,

    -- The order this return belongs to (e.g. 'ORD-1001').
    order_id      VARCHAR(50)  NOT NULL,

    -- The specific item being returned (e.g. 'ITEM-1').
    item_id       VARCHAR(50)  NOT NULL,

    -- Human-readable item name shown in the UI.
    item_name     VARCHAR(150) NOT NULL,

    -- Why the customer is returning the item (e.g. 'defective').
    reason        VARCHAR(50)  NOT NULL,

    -- Date the return was requested.
    requested_at  DATE         NOT NULL,

    -- Current lifecycle stage stored as text
    -- (REQUESTED, RECEIVED, INSPECTED, REFUND_APPROVED, REFUNDED).
    stage         VARCHAR(30)  NOT NULL,

    -- Refund amount in USD.
    amount        DOUBLE       NOT NULL
);
