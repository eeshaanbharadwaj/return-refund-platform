import express from 'express';
import cors from 'cors';
import config from './config/config.js';
import returnRoutes from './routes/returnRoutes.js';
import { requestLogger } from './middleware/requestLogger.js';
import { errorHandler, notFoundHandler } from './middleware/errorHandler.js';

/**
 * server.js — Express application entry point.
 *
 * Architecture:
 *   React (5173) → Express API (3000) → [optional] Spring Boot (8080) → H2 DB
 *
 * By default the API uses an in-memory store so it runs standalone after
 * `npm install && npm start`. Set USE_SPRING_BOOT=true to proxy to Spring Boot.
 */

const app = express();

// ---------------------------------------------------------------------------
// Global middleware
// ---------------------------------------------------------------------------

/** Allow the React dev server to call this API during development */
app.use(
  cors({
    origin: config.corsOrigin,
    methods: ['GET', 'POST', 'PUT', 'DELETE', 'OPTIONS'],
  }),
);

/** Parse incoming JSON request bodies */
app.use(express.json());

/** Log every request and response */
app.use(requestLogger);

// ---------------------------------------------------------------------------
// Health check — useful when wiring up the frontend or load balancer
// ---------------------------------------------------------------------------

app.get('/health', (req, res) => {
  res.status(200).json({
    status: 'ok',
    service: 'return-refund-express-api',
    mode: config.useSpringBoot ? 'spring-boot-proxy' : 'in-memory',
    springBootUrl: config.springBootUrl,
  });
});

// ---------------------------------------------------------------------------
// API routes
// ---------------------------------------------------------------------------

app.use('/api/returns', returnRoutes);

// ---------------------------------------------------------------------------
// Error handling (must come after routes)
// ---------------------------------------------------------------------------

app.use(notFoundHandler);
app.use(errorHandler);

// ---------------------------------------------------------------------------
// Start the server
// ---------------------------------------------------------------------------

app.listen(config.port, () => {
  console.log('='.repeat(60));
  console.log('  Return & Refund Platform — Express API');
  console.log('='.repeat(60));
  console.log(`  Listening on  http://localhost:${config.port}`);
  console.log(`  Health      http://localhost:${config.port}/health`);
  console.log(`  Returns API http://localhost:${config.port}/api/returns`);
  console.log(`  Mode        ${config.useSpringBoot ? 'Spring Boot proxy → ' + config.springBootUrl : 'In-memory (standalone)'}`);
  console.log(`  CORS origin ${config.corsOrigin}`);
  console.log('='.repeat(60));
});

export default app;
