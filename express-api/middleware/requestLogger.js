/**
 * requestLogger — Express middleware that logs every incoming API request.
 * Runs before route handlers so you can trace the full request lifecycle.
 */
export function requestLogger(req, res, next) {
  const start = Date.now();

  console.log(`[Request] ${req.method} ${req.originalUrl}`);

  if (Object.keys(req.body || {}).length > 0) {
    console.log('[Request] Body:', req.body);
  }

  // Log the response status once the response finishes
  res.on('finish', () => {
    const duration = Date.now() - start;
    console.log(`[Response] ${req.method} ${req.originalUrl} → ${res.statusCode} (${duration}ms)`);
  });

  next();
}
