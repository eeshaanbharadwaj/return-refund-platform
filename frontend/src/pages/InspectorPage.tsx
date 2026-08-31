import { useState } from 'react'
import { LoadingState, ErrorState } from '../components/common/StateViews'
import { InspectionQueueTable } from '../features/inspector/components/InspectionQueueTable'
import { InspectionDetail } from '../features/inspector/components/InspectionDetail'
import { AuditTrailsSection } from '../features/inspector/components/AuditTrailsSection'
import { useInspectionQueue } from '../features/inspector/hooks/useInspectionQueue'
import type {
  InspectionItem,
  InspectionResult,
} from '../features/inspector/types/inspection'

/**
 * Warehouse Inspector dashboard: a queue of returns awaiting inspection
 * and a detail view to log condition + disposition. Handles loading,
 * error and empty states against a mock service (no backend).
 */
export default function InspectorPage() {
  const { status, items, error, reload, recordInspection } =
    useInspectionQueue()

  const [selected, setSelected] = useState<InspectionItem | null>(null)

  const handleSave = (result: InspectionResult) => {
    void recordInspection(result).then((ok) => {
      if (ok) {
        setSelected(null)
      }
    })
  }

  return (
    <section className="space-y-6">
      <header className="space-y-1">
        <h1 className="text-2xl font-semibold tracking-tight text-ink-900">
          Warehouse Inspector
        </h1>
        <p className="text-sm text-ink-500">
          Receive returned items, grade their condition and set a disposition.
        </p>
      </header>

      {status === 'loading' ? <LoadingState /> : null}

      {status === 'error' ? (
        <ErrorState
          title="Couldn’t load the inspection queue"
          message={error ?? 'An unexpected error occurred.'}
          onRetry={reload}
        />
      ) : null}

      {status === 'success' ? (
        <div className="space-y-6">
          <InspectionQueueTable items={items} onInspect={setSelected} />
          <AuditTrailsSection 
            title="Inspector Audit Trails"
            description="View detailed audit logs for any return request."
          />
        </div>
      ) : null}

      {selected ? (
        <InspectionDetail
          key={selected.id}
          item={selected}
          onSave={handleSave}
          onClose={() => setSelected(null)}
        />
      ) : null}
    </section>
  )
}
