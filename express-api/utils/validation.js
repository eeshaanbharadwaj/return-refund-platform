import { isValidStage } from '../constants/returnStages.js';

/**
 * Validates the request body for POST /api/returns.
 * Returns an object of field → error message, or null if valid.
 * @param {Record<string, unknown>} body
 * @returns {Record<string, string> | null}
 */
export function validateCreateReturn(body) {
  const errors = {};

  if (!body.orderId || typeof body.orderId !== 'string' || !body.orderId.trim()) {
    errors.orderId = 'orderId is required';
  }

  if (!body.itemId || typeof body.itemId !== 'string' || !body.itemId.trim()) {
    errors.itemId = 'itemId is required';
  }

  if (!body.itemName || typeof body.itemName !== 'string' || !body.itemName.trim()) {
    errors.itemName = 'itemName is required';
  }

  if (!body.reason || typeof body.reason !== 'string' || !body.reason.trim()) {
    errors.reason = 'reason is required';
  }

  if (body.amount === undefined || body.amount === null) {
    errors.amount = 'amount is required';
  } else if (typeof body.amount !== 'number' || body.amount <= 0) {
    errors.amount = 'amount must be a number greater than 0';
  }

  return Object.keys(errors).length > 0 ? errors : null;
}

/**
 * Validates the request body for PUT /api/returns/:id/status.
 * @param {Record<string, unknown>} body
 * @returns {Record<string, string> | null}
 */
export function validateUpdateStatus(body) {
  const errors = {};

  if (!body.stage) {
    errors.stage = 'stage is required';
  } else if (typeof body.stage !== 'string' || !isValidStage(body.stage)) {
    errors.stage = `stage must be one of: REQUESTED, RECEIVED, INSPECTED, REFUND_APPROVED, REFUNDED`;
  }

  return Object.keys(errors).length > 0 ? errors : null;
}

/**
 * Parses and validates a route :id parameter as a positive integer.
 * @param {string} idParam
 * @returns {{ id: number } | { error: string }}
 */
export function parseIdParam(idParam) {
  const id = Number(idParam);

  if (!Number.isInteger(id) || id <= 0) {
    return { error: 'id must be a positive integer' };
  }

  return { id };
}
