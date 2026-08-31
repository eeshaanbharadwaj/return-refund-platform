import { useEffect, useState } from 'react'
import { Modal, OptionCards } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { formatCurrency, formatDate } from '../../../lib/format'
import { ITEM_CONDITIONS, DISPOSITIONS } from '../types/inspection'
import type {
  InspectionItem,
  ItemCondition,
  Disposition,
  InspectionResult,
} from '../types/inspection'
import { AuditTrail } from '../../customer/components/AuditTrail'
import { fetchAuditLogs, type AuditLogEntry } from '../../customer/services/auditService'

interface InspectionDetailProps {
  item: InspectionItem
  onSave: (result: InspectionResult) => void
  onClose: () => void
}

interface MetaRowProps {
  label: string
  value: string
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
 * Detail view for a single return: shows its context and lets the
 * inspector log item condition and choose a disposition. Local state is
 * initialised from any previously recorded values.
 */
export function InspectionDetail({
  item,
  onSave,
  onClose,
}: InspectionDetailProps) {
  const [condition, setCondition] = useState<ItemCondition | ''>(
    item.condition ?? '',
  )
  const [disposition, setDisposition] = useState<Disposition | ''>(
    item.disposition ?? '',
  )
  const [auditEntries, setAuditEntries] = useState<AuditLogEntry[]>([])
  const [auditLoading, setAuditLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    setAuditLoading(true)
    void fetchAuditLogs(item.id)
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
  }, [item.id])

  const canSave = Boolean(condition && disposition)

  const handleSave = () => {
    if (!condition || !disposition) return
    onSave({ id: item.id, condition, disposition })
  }

  return (
    <Modal
      title="Inspect return"
      description="Grade the item condition and choose a disposition."
      onClose={onClose}
      labelledById="inspection-detail-title"
    >
      <div className="space-y-5 px-5 py-5">
        {/* Context */}
        <div className="rounded-lg border border-ink-100 bg-ink-50/50 px-4 py-2">
          <MetaRow label="Return" value={item.id} />
          <MetaRow label="Item" value={item.itemName} />
          <MetaRow label="Customer" value={item.customerName} />
          <MetaRow label="Requested" value={formatDate(item.requestedAt)} />
          <MetaRow label="Refund value" value={formatCurrency(item.amount)} />
        </div>

        {/* Condition */}
        <div className="space-y-2">
          <p className="text-sm font-medium text-ink-700">Item condition</p>
          <OptionCards
            name="condition"
            options={ITEM_CONDITIONS}
            value={condition}
            onChange={setCondition}
          />
        </div>

        {/* Disposition */}
        <div className="space-y-2">
          <p className="text-sm font-medium text-ink-700">Disposition</p>
          <OptionCards
            name="disposition"
            options={DISPOSITIONS}
            value={disposition}
            onChange={setDisposition}
          />
        </div>

        <div className="space-y-2">
          <p className="text-sm font-medium text-ink-700">Audit trail</p>
          <AuditTrail entries={auditEntries} loading={auditLoading} />
        </div>

        {/* Actions */}
        <div className="flex items-center justify-end gap-2 pt-1">
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button onClick={handleSave} disabled={!canSave}>
            Save inspection
          </Button>
        </div>
      </div>
    </Modal>
  )
}
