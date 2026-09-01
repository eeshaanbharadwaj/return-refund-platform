import { Card, CardHeader } from '../../../components/ui/Card'
import { Badge } from '../../../components/ui/Badge'
import type { BadgeTone } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import {
  Table,
  TableHead,
  TableBody,
  TableRow,
  TableCell,
} from '../../../components/ui/Table'
import { formatCurrency, formatDate } from '../../../lib/format'
import { refundStatusLabel } from '../types/refunds'
import type { ReconciliationEntry, RefundStatus } from '../types/refunds'
import { triggerRefundCallback } from '../services/analystService'
import { useState } from 'react'

interface ReconciliationTableProps {
  entries: ReconciliationEntry[]
}

const REFUND_STATUS_TONE: Record<RefundStatus, BadgeTone> = {
  pending: 'pending',
  approved: 'info',
  paid: 'positive',
  failed: 'danger',
}

const COLUMNS = ['Refund', 'Item', 'Amount', 'Status', 'Updated', 'Actions'] as const

/**
 * Reconciliation ledger listing each refund's payment status
 * (Pending, Approved, Paid, Failed).
 */
export function ReconciliationTable({ entries }: ReconciliationTableProps) {
  const [processingId, setProcessingId] = useState<string | null>(null)

  const handleCompleteRefund = async (entryId: string) => {
    setProcessingId(entryId)
    try {
      await triggerRefundCallback(entryId)
      // Force a page reload to refresh the data
      window.location.reload()
    } catch (error) {
      console.error('Failed to complete refund:', error)
      alert('Failed to complete refund. Please try again.')
    } finally {
      setProcessingId(null)
    }
  }

  return (
    <Card>
      <CardHeader
        title="Reconciliation"
        description="Payment status across all recent refunds."
        action={<Badge tone="neutral">{entries.length} records</Badge>}
      />
      <Table>
        <TableHead columns={COLUMNS} />
        <TableBody>
          {entries.map((entry) => (
            <TableRow key={entry.id}>
              <TableCell mono strong>
                {entry.id}
              </TableCell>
              <TableCell>
                <span className="font-medium text-ink-800">
                  {entry.itemName}
                </span>
                <span className="mt-0.5 block text-xs text-ink-400">
                  {entry.orderId}
                </span>
              </TableCell>
              <TableCell strong>{formatCurrency(entry.amount)}</TableCell>
              <TableCell>
                <Badge tone={REFUND_STATUS_TONE[entry.status]} dot>
                  {refundStatusLabel(entry.status)}
                </Badge>
              </TableCell>
              <TableCell>{formatDate(entry.updatedAt)}</TableCell>
              <TableCell>
                {entry.status === 'approved' && (
                  <Button
                    size="sm"
                    variant="primary"
                    onClick={() => handleCompleteRefund(entry.id)}
                    disabled={processingId === entry.id}
                  >
                    {processingId === entry.id ? 'Processing...' : 'Complete Refund'}
                  </Button>
                )}
                {entry.status === 'paid' && (
                  <Badge tone="positive" size="sm">Completed</Badge>
                )}
                {entry.status === 'pending' && (
                  <Badge tone="neutral" size="sm">Awaiting Approval</Badge>
                )}
                {entry.status === 'failed' && (
                  <Badge tone="danger" size="sm">Failed</Badge>
                )}
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Card>
  )
}
