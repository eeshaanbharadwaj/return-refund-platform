import { RETURNS_API_BASE } from '../../../config/api'
import type {
  Disposition,
  InspectionItem,
  InspectionResult,
  ItemCondition,
} from '../types/inspection'

/**
 * Data-access layer for the inspector dashboard backed by real APIs.
 */

interface ApiInspectionItem {
  id: string
  orderId: string
  itemName: string
  customerName: string
  requestedAt: string
  amount: number
  status: 'awaiting_receipt' | 'awaiting_inspection' | 'inspected'
  condition?: 'good' | 'damaged' | 'missing_parts'
  disposition?: 'resale' | 'refurbish' | 'dispose'
}

/** GET /api/returns/inspection-queue */
export async function fetchInspectionQueue(): Promise<InspectionItem[]> {
  const response = await fetch(`${RETURNS_API_BASE}/inspection-queue`)
  if (!response.ok) {
    throw new Error(`Failed to load inspection queue (${response.status})`)
  }

  const data = (await response.json()) as ApiInspectionItem[]
  return data.map((item) => ({
    ...item,
    condition: item.condition as ItemCondition | undefined,
    disposition: item.disposition as Disposition | undefined,
  }))
}

/** PUT /api/returns/{id}/inspection */
export async function submitInspectionResult(
  result: InspectionResult,
): Promise<void> {
  if (result.status === 'awaiting_receipt') {
    const receiptResponse = await fetch(`${RETURNS_API_BASE}/${result.id}/status`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ stage: 'RECEIVED' }),
    })

    if (!receiptResponse.ok) {
      throw new Error(`Failed to record receipt (${receiptResponse.status})`)
    }
  }

  const response = await fetch(`${RETURNS_API_BASE}/${result.id}/inspection`, {
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      condition: result.condition.toUpperCase(),
      disposition: result.disposition.toUpperCase(),
    }),
  })

  if (!response.ok) {
    throw new Error(`Failed to save inspection (${response.status})`)
  }
}
