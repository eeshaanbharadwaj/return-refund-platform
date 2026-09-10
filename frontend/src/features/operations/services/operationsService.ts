import { ANALYTICS_API_BASE, RETURNS_API_BASE } from '../../../config/api'
import type {
  AgeingBucket,
  Kpi,
  OperationsAlert,
  OperationsAnalytics,
  RecoveryByDisposition,
  RefundStatusSlice,
} from '../types/operations'

interface RawKpi {
  id: string
  label: string
  value: string
  caption?: string
  helper?: string
  delta?: string
  trend?: string
  deltaType?: string
}

interface RawAgeing {
  bucket?: string
  range?: string
  count: number
}

interface RawStatus {
  status?: RefundStatusSlice['status']
  label?: RefundStatusSlice['status']
  count: number
}

interface RawRecovery {
  disposition?: RecoveryByDisposition['disposition']
  label?: RecoveryByDisposition['disposition']
  value: number
}

interface RawDashboard {
  kpis?: RawKpi[]
  ageing?: RawAgeing[]
  refundStatus?: RawStatus[]
  recovery?: RawRecovery[]
  alerts?: OperationsAlert[]
}

function mapTrend(value?: string): Kpi['trend'] {
  if (value === 'up' || value === 'positive') return 'up'
  if (value === 'down' || value === 'negative') return 'down'
  return undefined
}

function normalize(payload: RawDashboard): OperationsAnalytics {
  return {
    kpis: (payload.kpis ?? []).map((kpi) => ({
      id: kpi.id,
      label: kpi.label,
      value: kpi.value,
      caption: kpi.caption ?? kpi.helper ?? '',
      delta: kpi.delta,
      trend: mapTrend(kpi.trend ?? kpi.deltaType),
    })),
    ageing: (payload.ageing ?? []).map((row) => ({
      bucket: row.bucket ?? row.range ?? '',
      count: row.count,
    })) as AgeingBucket[],
    refundStatus: (payload.refundStatus ?? []).map((row) => ({
      status: (row.status ?? row.label ?? 'Pending') as RefundStatusSlice['status'],
      count: row.count,
    })),
    recovery: (payload.recovery ?? []).map((row) => ({
      disposition: (row.disposition ?? row.label ?? 'Resale') as RecoveryByDisposition['disposition'],
      value: row.value,
    })),
    alerts: payload.alerts ?? [],
  }
}

async function readDashboard(url: string): Promise<OperationsAnalytics> {
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Failed to load operations analytics (${response.status})`)
  }
  return normalize((await response.json()) as RawDashboard)
}

/**
 * Prefer the analytics microservice; fall back to the core return-service
 * aggregate if it is unavailable or errors (network failure, non-2xx,
 * malformed JSON). The two backends do not guarantee identical response
 * shapes (see the `??` fallbacks in `normalize()` above), which is why this
 * function is tolerant of either succeeding. The original failure reason
 * from the analytics service is intentionally not propagated to the caller
 * (only the fallback's outcome matters to the UI), but it is logged here so
 * an analytics-service outage remains visible for debugging instead of
 * being completely silent.
 */
export async function fetchOperationsAnalytics(): Promise<OperationsAnalytics> {
  try {
    return await readDashboard(`${ANALYTICS_API_BASE}/dashboard`)
  } catch (err) {
    console.warn('Analytics service unavailable, falling back to core aggregate:', err)
    return readDashboard(`${RETURNS_API_BASE}/operations/analytics`)
  }
}
