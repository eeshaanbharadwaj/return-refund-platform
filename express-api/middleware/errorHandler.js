import { ReturnNotFoundError, UpstreamServiceError } from '../services/returnService.js';

/**
 * notFoundHandler — catches requests to undefined routes.
 * Must be registered after all route definitions.
 */
export function notFoundHandler(req, res) {
  console.warn('[Error] Route not found:', req.method, req.originalUrl);
  res.status(404).json({
    timestamp: new Date().toISOString(),
    status: 404,
    error: 'Not Found',
    message: `Cannot ${req.method} ${req.originalUrl}`,
  });
}

/**
 * Builds a consistent error JSON body (mirrors Spring Boot GlobalExceptionHandler).
 * @param {number} status
 * @param {string} error
 * @param {string} message
 */
function buildErrorBody(status, error, message) {
  return {
    timestamp: new Date().toISOString(),
    status,
    error,
    message,
  };
}

/**
 * errorHandler — global Express error middleware (4 arguments).
 * Converts thrown errors into consistent JSON error responses.
 */
export function errorHandler(err, req, res, next) {
  if (res.headersSent) {
    return next(err);
  }

  if (err instanceof ReturnNotFoundError) {
    console.warn('[Error] Not found:', err.message);
    return res.status(404).json(buildErrorBody(404, 'Not Found', err.message));
  }

  if (err instanceof UpstreamServiceError) {
    console.error('[Error] Upstream:', err.message);
    return res.status(err.status).json(buildErrorBody(err.status, 'Upstream Error', err.message));
  }

  console.error('[Error] Unhandled exception:', err);

  res.status(500).json({
    timestamp: new Date().toISOString(),
    status: 500,
    error: 'Internal Server Error',
    message: err.message || 'An unexpected error occurred',
  });
}
