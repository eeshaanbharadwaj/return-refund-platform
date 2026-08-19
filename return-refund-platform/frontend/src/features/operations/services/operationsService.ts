import type { OperationsAnalytics } from '../types/operations'

/**
 * Data-access layer for the operations dashboard backed by real APIs.
 */

const RETURNS_API_BASE =
  import.meta.env.VITE_RETURNS_API_BASE_URL?.trim() ||
  'http://localhost:8080/api/returns'

/** GET /api/returns/operations/analytics */
export async function fetchOperationsAnalytics(): Promise<OperationsAnalytics> {
  const response = await fetch(`${RETURNS_API_BASE}/operations/analytics`)
  if (!response.ok) {
    throw new Error(`Failed to load operations analytics (${response.status})`)
  }

  return (await response.json()) as OperationsAnalytics
}
