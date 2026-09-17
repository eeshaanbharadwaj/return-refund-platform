import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchAnalystDashboard, submitRefundDecision } from '../features/analyst/services/analystService'
import { fetchInspectionQueue, submitInspectionResult } from '../features/inspector/services/inspectorService'
import { fetchOperationsAnalytics } from '../features/operations/services/operationsService'

const jsonResponse = (body: unknown, ok = true, status = 200) =>
  ({ ok, status, json: () => Promise.resolve(body) }) as Response

describe('dashboard services', () => {
  beforeEach(() => {
    globalThis.fetch = vi.fn()
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('maps the inspector queue and records receipt before inspection', async () => {
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse([
        {
          id: 'RET-1',
          orderId: 'ORD-1',
          itemName: 'Headphones',
          customerName: 'Customer 1',
          requestedAt: '2026-09-15',
          amount: 50,
          status: 'awaiting_receipt',
        },
      ]))
      .mockResolvedValueOnce(jsonResponse({ stage: 'RECEIVED' }))
      .mockResolvedValueOnce(jsonResponse({ stage: 'INSPECTED' }))

    const queue = await fetchInspectionQueue()
    await submitInspectionResult({
      id: 'RET-1',
      status: queue[0].status,
      condition: 'good',
      disposition: 'resale',
    })

    expect(queue[0].condition).toBeUndefined()
    expect(fetch).toHaveBeenNthCalledWith(2, '/api/returns/RET-1/status', expect.objectContaining({
      method: 'PUT',
      body: JSON.stringify({ stage: 'RECEIVED' }),
    }))
    expect(fetch).toHaveBeenNthCalledWith(3, '/api/returns/RET-1/inspection', expect.objectContaining({
      method: 'PUT',
      body: JSON.stringify({ condition: 'GOOD', disposition: 'RESALE' }),
    }))
  })

  it('reports inspector API failures', async () => {
    vi.mocked(fetch).mockResolvedValue(jsonResponse({}, false, 503))

    await expect(fetchInspectionQueue()).rejects.toThrow('Failed to load inspection queue (503)')
  })

  it('loads analyst data and submits an uppercase decision', async () => {
    vi.mocked(fetch)
      .mockResolvedValueOnce(jsonResponse({ pending: [], reconciliation: [] }))
      .mockResolvedValueOnce(jsonResponse({}))

    await expect(fetchAnalystDashboard()).resolves.toEqual({ pending: [], reconciliation: [] })
    await submitRefundDecision({ id: 'RET-2', decision: 'approve' })

    expect(fetch).toHaveBeenNthCalledWith(2, '/api/returns/RET-2/decision', expect.objectContaining({
      method: 'PUT',
      body: JSON.stringify({ decision: 'APPROVE', rejectionReason: undefined }),
    }))
  })

  it('loads operations analytics from the core returns endpoint', async () => {
    vi.mocked(fetch).mockResolvedValue(jsonResponse({
      kpis: [{ id: 'total', label: 'Total returns', value: '2' }],
      ageing: [],
      refundStatus: [],
      recovery: [],
    }))

    const analytics = await fetchOperationsAnalytics()

    expect(analytics.kpis[0].value).toBe('2')
    expect(fetch).toHaveBeenCalledWith('/api/returns/operations/analytics')
  })

  it('reports operations API failures', async () => {
    vi.mocked(fetch).mockResolvedValue(jsonResponse({}, false, 500))

    await expect(fetchOperationsAnalytics()).rejects.toThrow(
      'Failed to load operations analytics (500)',
    )
  })
})
