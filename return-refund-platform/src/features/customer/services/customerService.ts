import { MOCK_ORDERS, MOCK_RETURNS } from '../data/mockData'
import type { Order, ReturnReason, ReturnRequest } from '../types/returns'

/**
 * Mock data-access layer for the customer dashboard. Simulates network
 * latency and (optionally) failures so the UI can exercise loading and
 * error states. No real backend calls are made.
 */

const LATENCY_MS = 850

const wait = (ms: number) =>
  new Promise<void>((resolve) => setTimeout(resolve, ms))

export interface CustomerDashboardData {
  orders: Order[]
  returns: ReturnRequest[]
}

/** Simulated "GET /customer/dashboard". */
export async function fetchCustomerDashboard(): Promise<CustomerDashboardData> {
  await wait(LATENCY_MS)
  return {
    orders: MOCK_ORDERS.map((o) => ({ ...o, items: [...o.items] })),
    returns: MOCK_RETURNS.map((r) => ({ ...r })),
  }
}

export interface SubmitReturnInput {
  orderId: string
  itemId: string
  itemName: string
  reason: ReturnReason
  amount: number
  /**
   * Demo hook: when true the request deterministically fails so the
   * error state can be showcased without a backend.
   */
  simulateFailure?: boolean
}

/** Simulated "POST /returns". Resolves with the newly created return. */
export async function submitReturnRequest(
  input: SubmitReturnInput,
): Promise<ReturnRequest> {
  await wait(LATENCY_MS)

  if (input.simulateFailure) {
    throw new Error(
      'We could not submit your return request. Please try again.',
    )
  }

  return {
    id: `RET-${Math.floor(1000 + Math.random() * 9000)}`,
    orderId: input.orderId,
    itemId: input.itemId,
    itemName: input.itemName,
    reason: input.reason,
    requestedAt: new Date().toISOString().slice(0, 10),
    stage: 'requested',
    amount: input.amount,
  }
}
