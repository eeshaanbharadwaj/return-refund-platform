import { LoadingState, ErrorState } from '../components/common/StateViews'
import { KpiCards } from '../features/operations/components/KpiCards'
import { AgeingChart } from '../features/operations/components/AgeingChart'
import { RefundStatusChart } from '../features/operations/components/RefundStatusChart'
import { RecoverySummary } from '../features/operations/components/RecoverySummary'
import { AlertsPanel } from '../features/operations/components/AlertsPanel'
import { AuditTrailsSection } from '../features/operations/components/AuditTrailsSection'
import { useOperationsAnalytics } from '../features/operations/hooks/useOperationsAnalytics'
import { FeedbackDashboard } from '../features/feedback/components/FeedbackDashboard'

/**
 * Inventory Operations dashboard: headline KPIs plus analytics charts
 * (return ageing, refund-status breakdown, recovery value by
 * disposition). Backed by the analytics microservice using live return data.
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
          <AlertsPanel alerts={data.alerts ?? []} />

          <div className="grid gap-6 lg:grid-cols-2">
            <AgeingChart data={data.ageing} />
            <RefundStatusChart data={data.refundStatus} />
          </div>

          <RecoverySummary data={data.recovery} />
          
          <FeedbackDashboard />
          
          <AuditTrailsSection 
            title="Operations Audit Trails"
            description="View detailed audit logs for any return request."
          />
        </div>
      ) : null}
    </section>
  )
}
