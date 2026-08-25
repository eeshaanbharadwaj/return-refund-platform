import { LoadingState, ErrorState } from '../components/common/StateViews'
import { KpiCards } from '../features/operations/components/KpiCards'
import { AgeingChart } from '../features/operations/components/AgeingChart'
import { RefundStatusChart } from '../features/operations/components/RefundStatusChart'
import { RecoverySummary } from '../features/operations/components/RecoverySummary'
import { useOperationsAnalytics } from '../features/operations/hooks/useOperationsAnalytics'

/**
 * Inventory Operations dashboard: headline KPIs plus analytics charts
 * (return ageing, refund-status breakdown, recovery value by
 * disposition). Handles loading and error states against a mock
 * service (no backend).
 */
export default function OperationsPage() {
  const { status, data, error, reload } = useOperationsAnalytics()

  return (
    <section className="space-y-6">
      <header className="space-y-1">
        <h1 className="text-2xl font-semibold tracking-tight text-ink-900">
          Inventory Operations
        </h1>
        <p className="text-sm text-ink-500">
          Monitor returns throughput, refund health and recovered value.
        </p>
      </header>

      {status === 'loading' ? <LoadingState /> : null}

      {status === 'error' ? (
        <ErrorState
          title="Couldn’t load operations analytics"
          message={error ?? 'An unexpected error occurred.'}
          onRetry={reload}
        />
      ) : null}

      {status === 'success' && data ? (
        <div className="space-y-6">
          <KpiCards kpis={data.kpis} />

          <div className="grid gap-6 lg:grid-cols-2">
            <AgeingChart data={data.ageing} />
            <RefundStatusChart data={data.refundStatus} />
          </div>

          <RecoverySummary data={data.recovery} />
        </div>
      ) : null}
    </section>
  )
}
