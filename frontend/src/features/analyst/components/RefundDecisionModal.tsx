import { useState, useEffect } from 'react'
import { Modal } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { Badge } from '../../../components/ui/Badge'
import type { BadgeTone } from '../../../components/ui/Badge'
import { formatCurrency, formatDate } from '../../../lib/format'
import { inspectionOutcomeLabel } from '../types/refunds'
import type {
  PendingRefund,
  RefundDecisionInput,
  InspectionOutcome,
} from '../types/refunds'
import { AuditTrail } from '../../customer/components/AuditTrail'
import { fetchAuditLogs, type AuditLogEntry } from '../../customer/services/auditService'

interface RefundDecisionModalProps {
  refund: PendingRefund
  onDecide: (input: RefundDecisionInput) => void
  onClose: () => void
}

const OUTCOME_TONE: Record<InspectionOutcome, BadgeTone> = {
  good: 'positive',
  damaged: 'pending',
  missing_parts: 'danger',
}

interface MetaRowProps {
  label: string
  value: React.ReactNode
}

function MetaRow({ label, value }: MetaRowProps) {
  return (
    <div className="flex items-center justify-between gap-4 py-1.5">
      <span className="text-xs font-medium uppercase tracking-wide text-ink-400">
        {label}
      </span>
      <span className="text-sm font-medium text-ink-800">{value}</span>
    </div>
  )
}

/**
 * Detail view for a pending refund offering Approve / Reject actions.
 * A rejection reason is required before a rejection can be submitted.
 */
export function RefundDecisionModal({
  refund,
  onDecide,
  onClose,
}: RefundDecisionModalProps) {
  const [rejecting, setRejecting] = useState(false)
  const [rejectionReason, setRejectionReason] = useState('')
  const [auditEntries, setAuditEntries] = useState<AuditLogEntry[]>([])
  const [auditLoading, setAuditLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    setAuditLoading(true)
    void fetchAuditLogs(refund.id)
      .then((entries) => {
        if (!cancelled) setAuditEntries(entries)
      })
      .catch(() => {
        if (!cancelled) setAuditEntries([])
      })
      .finally(() => {
        if (!cancelled) setAuditLoading(false)
      })
    return () => {
      cancelled = true
    }
  }, [refund.id])

  const canReject = rejectionReason.trim().length > 0

  const handleApprove = () => {
    onDecide({ id: refund.id, decision: 'approve' })
  }

  const handleReject = () => {
    if (!canReject) return
    onDecide({
      id: refund.id,
      decision: 'reject',
      rejectionReason: rejectionReason.trim(),
    })
  }

  return (
    <Modal
      title="Review refund"
      description="Approve the refund or reject it with a reason."
      onClose={onClose}
      labelledById="refund-decision-title"
    >
      <div className="space-y-5 px-5 py-5">
        {/* Context */}
        <div className="rounded-lg border border-ink-100 bg-ink-50/50 px-4 py-2">
          <MetaRow label="Refund" value={refund.id} />
          <MetaRow label="Item" value={refund.itemName} />
          <MetaRow label="Order" value={refund.orderId} />
          <MetaRow label="Customer" value={refund.customerName} />
          <MetaRow
            label="Inspection"
            value={
              <Badge tone={OUTCOME_TONE[refund.outcome]}>
                {inspectionOutcomeLabel(refund.outcome)}
              </Badge>
            }
          />
          <MetaRow label="Inspected" value={formatDate(refund.inspectedAt)} />
        </div>

        {/* Amount emphasis */}
        <div className="flex items-center justify-between rounded-lg border border-ink-200 px-4 py-3">
          <span className="text-sm font-medium text-ink-600">
            Refund amount
          </span>
          <span className="text-lg font-semibold tabular-nums text-ink-900">
            {formatCurrency(refund.amount)}
          </span>
        </div>

        {/* Rejection reason (shown when rejecting) */}
        {rejecting ? (
          <div className="space-y-1.5">
            <label
              htmlFor="rejection-reason"
              className="block text-sm font-medium text-ink-700"
            >
              Rejection reason
            </label>
            <textarea
              id="rejection-reason"
              rows={3}
              value={rejectionReason}
              onChange={(e) => setRejectionReason(e.target.value)}
              placeholder="Explain why this refund is being rejected…"
              className="w-full resize-none rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm text-ink-800 transition-colors duration-150 placeholder:text-ink-300 hover:border-ink-300 focus:border-accent-500"
            />
          </div>
        ) : null}

        {/* Audit trail */}
        <div className="space-y-2">
          <p className="text-sm font-medium text-ink-700">Audit trail</p>
          <AuditTrail entries={auditEntries} loading={auditLoading} />
        </div>

        {/* Actions */}
        <div className="flex items-center justify-end gap-2 pt-1">
          {rejecting ? (
            <>
              <Button variant="secondary" onClick={() => setRejecting(false)}>
                Back
              </Button>
              <Button
                variant="primary"
                onClick={handleReject}
                disabled={!canReject}
                className="bg-status-danger-text hover:opacity-90"
              >
                Confirm rejection
              </Button>
            </>
          ) : (
            <>
              <Button variant="secondary" onClick={() => setRejecting(true)}>
                Reject
              </Button>
              <Button variant="primary" onClick={handleApprove}>
                Approve refund
              </Button>
            </>
          )}
        </div>
      </div>
    </Modal>
  )
}
