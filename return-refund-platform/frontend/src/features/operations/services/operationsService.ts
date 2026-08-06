import { MOCK_OPERATIONS_ANALYTICS } from '../data/mockData'
import type { OperationsAnalytics } from '../types/operations'

/**
 * Mock data-access layer for the operations dashboard. Simulates latency
 * so loading/error states are exercisable. No real backend calls.
 */

const LATENCY_MS = 850

const wait = (ms: number) =>
  new Promise<void>((resolve) => setTimeout(resolve, ms))

/** Simulated "GET /operations/analytics". */
export async function fetchOperationsAnalytics(): Promise<OperationsAnalytics> {
  await wait(LATENCY_MS)
  return {
    kpis: MOCK_OPERATIONS_ANALYTICS.kpis.map((k) => ({ ...k })),
    ageing: MOCK_OPERATIONS_ANALYTICS.ageing.map((a) => ({ ...a })),
    refundStatus: MOCK_OPERATIONS_ANALYTICS.refundStatus.map((r) => ({ ...r })),
    recovery: MOCK_OPERATIONS_ANALYTICS.recovery.map((r) => ({ ...r })),
  }
}
