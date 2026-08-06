import { MOCK_PENDING_REFUNDS, MOCK_RECONCILIATION } from '../data/mockData'
import type { PendingRefund, ReconciliationEntry } from '../types/refunds'

/**
 * Mock data-access layer for the analyst dashboard. Simulates latency so
 * loading/error states are exercisable. No real backend calls.
 */

const LATENCY_MS = 800

const wait = (ms: number) =>
  new Promise<void>((resolve) => setTimeout(resolve, ms))

export interface AnalystDashboardData {
  pending: PendingRefund[]
  reconciliation: ReconciliationEntry[]
}

/** Simulated "GET /analyst/dashboard". */
export async function fetchAnalystDashboard(): Promise<AnalystDashboardData> {
  await wait(LATENCY_MS)
  return {
    pending: MOCK_PENDING_REFUNDS.map((r) => ({ ...r })),
    reconciliation: MOCK_RECONCILIATION.map((r) => ({ ...r })),
  }
}
