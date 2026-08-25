import { Card, CardHeader } from '../../../components/ui/Card'
import { formatCurrency } from '../../../lib/format'
import { CHART_COLORS } from './chartTheme'
import type { RecoveryByDisposition } from '../types/operations'

interface RecoverySummaryProps {
  data: RecoveryByDisposition[]
}

const DISPOSITION_COLOR: Record<string, string> = {
  Resale: CHART_COLORS.positive,
  Refurbish: CHART_COLORS.pending,
  Dispose: CHART_COLORS.danger,
}

/**
 * Recovery-value summary broken down by disposition type. Uses inline
 * proportion bars (no chart library needed) so each disposition's share
 * of total recovered value is instantly readable.
 */
export function RecoverySummary({ data }: RecoverySummaryProps) {
  const total = data.reduce((sum, row) => sum + row.value, 0)
  const max = Math.max(...data.map((row) => row.value), 1)

  return (
    <Card className="p-5">
      <CardHeader
        title="Recovery value by disposition"
        description="Value recovered from returned inventory."
      />

      <div className="mt-2 space-y-4">
        {data.map((row) => {
          const share = total ? Math.round((row.value / total) * 100) : 0
          const width = Math.round((row.value / max) * 100)
          const color = DISPOSITION_COLOR[row.disposition]
          return (
            <div key={row.disposition} className="space-y-1.5">
              <div className="flex items-center justify-between text-sm">
                <span className="flex items-center gap-2 font-medium text-ink-700">
                  <span
                    className="h-2.5 w-2.5 rounded-full"
                    style={{ backgroundColor: color }}
                    aria-hidden="true"
                  />
                  {row.disposition}
                </span>
                <span className="tabular-nums font-semibold text-ink-900">
                  {formatCurrency(row.value)}
                  <span className="ml-2 text-xs font-normal text-ink-400">
                    {share}%
                  </span>
                </span>
              </div>
              <div className="h-2 w-full overflow-hidden rounded-full bg-ink-100">
                <div
                  className="h-full rounded-full transition-all duration-500"
                  style={{ width: `${width}%`, backgroundColor: color }}
                />
              </div>
            </div>
          )
        })}
      </div>

      <div className="mt-5 flex items-center justify-between border-t border-ink-100 pt-4">
        <span className="text-sm font-medium text-ink-600">Total recovered</span>
        <span className="text-lg font-semibold tabular-nums text-ink-900">
          {formatCurrency(total)}
        </span>
      </div>
    </Card>
  )
}
