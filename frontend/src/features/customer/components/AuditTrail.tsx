import { formatDate } from '../../../lib/format'
import type { AuditLogEntry } from '../services/auditService'

interface AuditTrailProps {
  entries: AuditLogEntry[]
  loading?: boolean
}

/**
 * Compact immutable event list from the centralized audit microservice.
 */
export function AuditTrail({ entries, loading }: AuditTrailProps) {
  if (loading) {
    return <p className="text-xs text-ink-400">Loading audit trail…</p>
  }

  if (entries.length === 0) {
    return (
      <p className="text-xs text-ink-400">
        No centralized audit events yet for this return.
      </p>
    )
  }

  return (
    <ol className="space-y-2">
      {entries.map((entry) => (
        <li key={entry.id} className="rounded-md border border-ink-100 bg-white px-3 py-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-ink-500">
            {entry.action}
          </p>
          <p className="mt-0.5 text-sm text-ink-700">
            {entry.details || `${entry.previousState ?? '—'} → ${entry.newState ?? '—'}`}
          </p>
          <p className="mt-0.5 text-xs text-ink-400">
            {entry.actor} · {formatDate(entry.timestamp)}
          </p>
        </li>
      ))}
    </ol>
  )
}
