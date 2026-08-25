import type {
  PendingRefund,
  ReconciliationEntry,
  RefundDecisionInput,
} from '../types/refunds'

/**
 * Data-access layer for the analyst dashboard backed by real APIs.
 */

const RETURNS_API_BASE =
  import.meta.env.VITE_RETURNS_API_BASE_URL?.trim() ||
  'http://localhost:8080/api/returns'

interface AnalystDashboardApiResponse {
  pending: PendingRefund[]
  reconciliation: ReconciliationEntry[]
}

export interface AnalystDashboardData {
  pending: PendingRefund[]
  reconciliation: ReconciliationEntry[]
}

/** GET /api/returns/analyst/dashboard */
export async function fetchAnalystDashboard(): Promise<AnalystDashboardData> {
  const response = await fetch(`${RETURNS_API_BASE}/analyst/dashboard`)
  if (!response.ok) {
    throw new Error(`Failed to load analyst dashboard (${response.status})`)
  }

  const data = (await response.json()) as AnalystDashboardApiResponse
  return data
}

/** PUT /api/returns/{id}/decision */
export async function submitRefundDecision(
  input: RefundDecisionInput,
): Promise<void> {
  const response = await fetch(`${RETURNS_API_BASE}/${input.id}/decision`, {
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      decision: input.decision.toUpperCase(),
      rejectionReason: input.rejectionReason,
    }),
  })

  if (!response.ok) {
    throw new Error(`Failed to submit refund decision (${response.status})`)
  }
}
