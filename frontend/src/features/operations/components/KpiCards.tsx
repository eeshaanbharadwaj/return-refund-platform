import { Card } from '../../../components/ui/Card'
import type { Kpi } from '../types/operations'

interface KpiCardsProps {
  kpis: Kpi[]
}

interface TrendPillProps {
  delta: string
  trend?: 'up' | 'down'
}

function TrendPill({ delta, trend }: TrendPillProps) {
  const positive = trend === 'up'
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-medium ${
        positive
          ? 'bg-status-positive-bg text-status-positive-text'
          : 'bg-status-info-bg text-status-info-text'
      }`}
    >
      {positive ? '↑' : '↓'} {delta}
    </span>
  )
}

/**
 * Headline KPI cards: total returns, avg processing time, recovery value
 * and refund success rate. Values are preformatted (incl. INR).
 */
export function KpiCards({ kpis }: KpiCardsProps) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {kpis.map((kpi) => (
        <Card key={kpi.id} className="p-5">
          <div className="flex items-start justify-between gap-3">
            <p className="text-xs font-medium uppercase tracking-wide text-ink-400">
              {kpi.label}
            </p>
            {kpi.delta ? (
              <TrendPill delta={kpi.delta} trend={kpi.trend} />
            ) : null}
          </div>
          <p className="mt-3 text-3xl font-semibold tabular-nums tracking-tight text-ink-900">
            {kpi.value}
          </p>
          <p className="mt-1 text-xs text-ink-500">{kpi.caption}</p>
        </Card>
      ))}
    </div>
  )
}
