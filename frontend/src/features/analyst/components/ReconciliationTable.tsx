import { Card, CardHeader } from '../../../components/ui/Card'
import { Badge } from '../../../components/ui/Badge'
import type { BadgeTone } from '../../../components/ui/Badge'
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

interface ReconciliationTableProps {
  entries: ReconciliationEntry[]
}

const REFUND_STATUS_TONE: Record<RefundStatus, BadgeTone> = {
  pending: 'pending',
  approved: 'info',
  paid: 'positive',
  failed: 'danger',
}

const COLUMNS = ['Refund', 'Item', 'Amount', 'Status', 'Updated'] as const

/**
 * Reconciliation ledger listing each refund's payment status
 * (Pending, Approved, Paid, Failed).
 */
export function ReconciliationTable({ entries }: ReconciliationTableProps) {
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
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Card>
  )
}
