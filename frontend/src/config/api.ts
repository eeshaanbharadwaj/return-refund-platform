/**
 * Base URLs for the Spring Boot core API and supporting microservices.
 * Vite proxies these paths in development so CORS is not required locally.
 */
export const RETURNS_API_BASE =
  import.meta.env.VITE_RETURNS_API_BASE_URL?.trim() ||
  'http://localhost:8080/api/returns'

export const ANALYTICS_API_BASE =
  import.meta.env.VITE_ANALYTICS_API_BASE_URL?.trim() ||
  'http://localhost:8083/api/analytics'

export const AUDIT_API_BASE =
  import.meta.env.VITE_AUDIT_API_BASE_URL?.trim() ||
  'http://localhost:8082/api/audit-logs'

export const NOTIFICATION_API_BASE =
  import.meta.env.VITE_NOTIFICATION_API_BASE_URL?.trim() ||
  'http://localhost:8081/api/notifications'

export const FEEDBACK_API_BASE =
  import.meta.env.VITE_FEEDBACK_API_BASE_URL?.trim() ||
  'http://localhost:8084/api/feedback'
