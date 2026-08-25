import { MOCK_ORDERS } from '../data/mockData'
import type { Order, ReturnReason, ReturnRequest, ReturnStage } from '../types/returns'

/**
 * Customer data-access layer.
 *
 * Orders are still local mock data for the demo, while returns now use
 * real HTTP calls through the Express API.
 */

const API_BASE =
  import.meta.env.VITE_RETURNS_API_BASE_URL?.trim() ||
  'http://localhost:8080/api/returns'

type ApiReturnStage =
  | 'REQUESTED'
  | 'RECEIVED'
  | 'INSPECTED'
  | 'REFUND_APPROVED'
  | 'REFUNDED'

interface ApiReturnRequest {
  id: number
  orderId: string
  itemId: string
  itemName: string
  reason: ReturnReason
  requestedAt: string
  stage: ApiReturnStage
  amount: number
}

export interface CustomerDashboardData {
  orders: Order[]
  returns: ReturnRequest[]
}

/** Reads customer-ready dashboard data from local orders + real returns API. */
export async function fetchCustomerDashboard(): Promise<CustomerDashboardData> {
  const response = await fetch(API_BASE)
  if (!response.ok) {
    throw new Error(`Failed to load returns (${response.status})`)
  }

  const apiReturns = (await response.json()) as ApiReturnRequest[]

  return {
    orders: MOCK_ORDERS.map((o) => ({ ...o, items: [...o.items] })),
    returns: apiReturns.map(mapApiReturnToDomain),
  }
}

export interface SubmitReturnInput {
  orderId: string
  itemId: string
  itemName: string
  reason: ReturnReason
  amount: number
  /** Demo-only hook to intentionally fail submissions from the UI. */
  simulateFailure?: boolean
}

/** Creates a return request via real API call and maps the response. */
export async function submitReturnRequest(
  input: SubmitReturnInput,
): Promise<ReturnRequest> {
  if (input.simulateFailure) {
    throw new Error(
      'We could not submit your return request. Please try again.',
    )
  }

  const response = await fetch(API_BASE, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      orderId: input.orderId,
      itemId: input.itemId,
      itemName: input.itemName,
      reason: input.reason,
      amount: input.amount,
    }),
  })

  if (!response.ok) {
    const message = await readApiErrorMessage(response)
    throw new Error(message)
  }

  const created = (await response.json()) as ApiReturnRequest
  return mapApiReturnToDomain(created)
}

function mapApiReturnToDomain(apiReturn: ApiReturnRequest): ReturnRequest {
  return {
    id: String(apiReturn.id),
    orderId: apiReturn.orderId,
    itemId: apiReturn.itemId,
    itemName: apiReturn.itemName,
    reason: apiReturn.reason,
    requestedAt: apiReturn.requestedAt,
    stage: mapStageToDomain(apiReturn.stage),
    amount: apiReturn.amount,
  }
}

function mapStageToDomain(stage: ApiReturnStage): ReturnStage {
  switch (stage) {
    case 'REQUESTED':
      return 'requested'
    case 'RECEIVED':
      return 'received'
    case 'INSPECTED':
      return 'inspected'
    case 'REFUND_APPROVED':
      return 'refund_approved'
    case 'REFUNDED':
      return 'refunded'
    default:
      return 'requested'
  }
}

async function readApiErrorMessage(response: Response): Promise<string> {
  try {
    const body = (await response.json()) as {
      message?: string
      messages?: Record<string, string>
    }

    if (body.message) {
      return body.message
    }

    if (body.messages && Object.keys(body.messages).length > 0) {
      const first = Object.values(body.messages)[0]
      if (first) {
        return first
      }
    }
  } catch {
    // Ignore JSON parse errors and fall through to generic error.
  }

  return `Request failed (${response.status})`
}
