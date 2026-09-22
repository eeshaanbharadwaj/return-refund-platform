/**
 * CAP-19 — Analyst domain types. Models refunds pending approval and
 * the reconciliation ledger of refund payment statuses. UI-free.
 */

/** Outcome recorded by the inspector, shown to the analyst. */
export type InspectionOutcome = 'good' | 'damaged' | 'missing_parts'

/** Fraud-risk classification supplied with a scored return request. */
export type RiskBand = 'LOW' | 'MEDIUM' | 'HIGH' | 'UNSCORED'

export function inspectionOutcomeLabel(value: InspectionOutcome): string {
  switch (value) {
    case 'good':
      return 'Good'
    case 'damaged':
      return 'Damaged'
    case 'missing_parts':
      return 'Missing parts'
    default:
      return value
  }
}

/** A refund awaiting an analyst decision. */
export interface PendingRefund {
  id: string
  orderId: string
  itemName: string
  customerName: string
  /** Refund amount in INR. */
  amount: number
  outcome: InspectionOutcome
  /** ISO date the item was inspected. */
  inspectedAt: string
  /** Fraud-risk details are absent until the scoring service responds. */
  riskBand?: RiskBand | null
  riskScore?: number | null
  riskFactors?: string[] | null
}

/** Decision the analyst can make on a pending refund. */
export type RefundDecision = 'approve' | 'reject'

export interface RefundDecisionInput {
  id: string
  decision: RefundDecision
  /** Required when rejecting. */
  rejectionReason?: string
}

/** Payment status used in the reconciliation ledger. */
export type RefundStatus = 'pending' | 'approved' | 'paid' | 'failed'

export interface RefundStatusOption {
  value: RefundStatus
  label: string
}

export const REFUND_STATUSES: readonly RefundStatusOption[] = [
  { value: 'pending', label: 'Pending' },
  { value: 'approved', label: 'Approved' },
  { value: 'paid', label: 'Paid' },
  { value: 'failed', label: 'Failed' },
] as const

export function refundStatusLabel(value: RefundStatus): string {
  return REFUND_STATUSES.find((s) => s.value === value)?.label ?? value
}

/** A row in the reconciliation ledger. */
export interface ReconciliationEntry {
  id: string
  orderId: string
  itemName: string
  /** Refund amount in INR. */
  amount: number
  status: RefundStatus
  /** ISO date of the last status change. */
  updatedAt: string
  /** Current lifecycle stage for determining if callback can be triggered */
  stage?: string
}
