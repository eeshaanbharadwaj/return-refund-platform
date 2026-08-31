import dotenv from 'dotenv';

// Load environment variables from .env (if present)
dotenv.config();

/**
 * Central application configuration.
 * Reads from process.env so the same code works locally and in deployment.
 */
const config = {
  /** Port the Express server listens on */
  port: Number(process.env.PORT) || 3000,

  /** When true, CRUD operations are forwarded to Spring Boot instead of in-memory store */
  useSpringBoot: process.env.USE_SPRING_BOOT === 'true',

  /** Base URL of the Spring Boot REST API (H2-backed) */
  springBootUrl: process.env.SPRING_BOOT_URL || 'http://localhost:8080',

  /** CORS allowed origin — React Vite dev server by default */
  corsOrigin: process.env.CORS_ORIGIN || 'http://localhost:5173',
};

export default config;
