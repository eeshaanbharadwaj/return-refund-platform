/**
 * CAP-19 — Customer domain types for orders, returns and the refund
 * lifecycle. Kept free of any UI concerns so they can be reused by the
 * inspector / analyst / operations views later.
 */

/** A purchasable line item that belongs to an order. */
export interface OrderItem {
  id: string
  name: string
  /** Unit price in USD. */
  price: number
}

/** A past order placed by the customer. */
export interface Order {
  id: string
  /** ISO date string (order placed date). */
  date: string
  items: OrderItem[]
}

/** Reasons a customer can pick when requesting a return. */
export type ReturnReason =
  | 'wrong_size'
  | 'defective'
  | 'not_as_described'
  | 'changed_mind'

export interface ReturnReasonOption {
  value: ReturnReason
  label: string
}

export const RETURN_REASONS: readonly ReturnReasonOption[] = [
  { value: 'wrong_size', label: 'Wrong size' },
  { value: 'defective', label: 'Defective' },
  { value: 'not_as_described', label: 'Not as described' },
  { value: 'changed_mind', label: 'Changed mind' },
] as const

/**
 * Ordered lifecycle stages of a return. The array order is meaningful —
 * it drives the timeline and "current stage" highlighting.
 */
export const RETURN_STAGES = [
  'requested',
  'received',
  'inspected',
  'refund_approved',
  'refunded',
] as const

export type ReturnStage = (typeof RETURN_STAGES)[number]

export interface ReturnStageMeta {
  id: ReturnStage
  label: string
  /** Short helper shown under the stage label. */
  description: string
}

export const RETURN_STAGE_META: readonly ReturnStageMeta[] = [
  {
    id: 'requested',
    label: 'Requested',
    description: 'Return request submitted.',
  },
  {
    id: 'received',
    label: 'Received',
    description: 'Item arrived at the warehouse.',
  },
  {
    id: 'inspected',
    label: 'Inspected',
    description: 'Condition graded by an inspector.',
  },
  {
    id: 'refund_approved',
    label: 'Refund Approved',
    description: 'Analyst approved the refund.',
  },
  {
    id: 'refunded',
    label: 'Refunded',
    description: 'Amount returned to your account.',
  },
] as const

/** An active or completed return tracked on the customer dashboard. */
export interface ReturnRequest {
  id: string
  orderId: string
  itemId: string
  itemName: string
  reason: ReturnReason
  /** ISO date string of when the return was requested. */
  requestedAt: string
  /** Current lifecycle stage. */
  stage: ReturnStage
  /** Refund amount in USD. */
  amount: number
}

/**
 * Draft produced by the return request form before it is sent to the
 * (mock) service. Carries the resolved order + item so the page can
 * build the service payload without re-looking-up ids.
 */
export interface SubmitReturnDraft {
  order: Order
  item: OrderItem
  reason: ReturnReason
  /** Demo-only flag to force a submission failure. */
  simulateFailure: boolean
}
