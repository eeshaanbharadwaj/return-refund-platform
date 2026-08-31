import { useState } from 'react'
import { LoadingState, ErrorState } from '../components/common/StateViews'
import { PendingRefundsTable } from '../features/analyst/components/PendingRefundsTable'
import { ReconciliationTable } from '../features/analyst/components/ReconciliationTable'
import { RefundDecisionModal } from '../features/analyst/components/RefundDecisionModal'
import { AuditTrailsSection } from '../features/analyst/components/AuditTrailsSection'
import { useAnalystDashboard } from '../features/analyst/hooks/useAnalystDashboard'
import type {
  PendingRefund,
  RefundDecisionInput,
} from '../features/analyst/types/refunds'

/**
 * Refund Analyst dashboard: a queue of refunds pending approval with an
 * approve/reject detail view, plus a reconciliation ledger of refund
 * payment statuses. Handles loading, error and empty states against a
 * mock service (no backend).
 */
export default function AnalystPage() {
  const { status, pending, reconciliation, error, reload, decideRefund } =
    useAnalystDashboard()

  const [selected, setSelected] = useState<PendingRefund | null>(null)

  const handleDecide = (input: RefundDecisionInput) => {
    void decideRefund(input).then((ok) => {
      if (ok) {
        setSelected(null)
      }
    })
  }

  return (
    <section className="space-y-6">
      <header className="space-y-1">
        <h1 className="text-2xl font-semibold tracking-tight text-ink-900">
          Refund Analyst
        </h1>
        <p className="text-sm text-ink-500">
          Approve or reject refunds and reconcile their payment status.
        </p>
      </header>

      {status === 'loading' ? <LoadingState /> : null}

      {status === 'error' ? (
        <ErrorState
          title="Couldn’t load the analyst dashboard"
          message={error ?? 'An unexpected error occurred.'}
          onRetry={reload}
        />
      ) : null}

      {status === 'success' ? (
        <div className="space-y-6">
          <PendingRefundsTable refunds={pending} onReview={setSelected} />
          <ReconciliationTable entries={reconciliation} />
          <AuditTrailsSection 
            title="Analyst Audit Trails"
            description="View detailed audit logs for any return request."
          />
        </div>
      ) : null}

      {selected ? (
        <RefundDecisionModal
          key={selected.id}
          refund={selected}
          onDecide={handleDecide}
          onClose={() => setSelected(null)}
        />
      ) : null}
    </section>
  )
}
