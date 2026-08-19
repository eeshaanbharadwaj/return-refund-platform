import type {
  Disposition,
  InspectionItem,
  InspectionResult,
  ItemCondition,
} from '../types/inspection'

/**
 * Data-access layer for the inspector dashboard backed by real APIs.
 */

const RETURNS_API_BASE =
  import.meta.env.VITE_RETURNS_API_BASE_URL?.trim() ||
  'http://localhost:8080/api/returns'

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
