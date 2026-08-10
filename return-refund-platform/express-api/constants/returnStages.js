/**
 * Valid lifecycle stages for a return request.
 * These values mirror the Spring Boot ReturnStage enum and the React frontend.
 */
export const RETURN_STAGES = [
  'REQUESTED',
  'RECEIVED',
  'INSPECTED',
  'REFUND_APPROVED',
  'REFUNDED',
];

/**
 * Checks whether a given stage string is a valid ReturnStage value.
 * @param {string} stage - Stage name from the client
 * @returns {boolean}
 */
export function isValidStage(stage) {
  return RETURN_STAGES.includes(stage);
}
