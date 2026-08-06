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
import { EmptyState } from '../../../components/common/StateViews'
import { formatCurrency, formatDate } from '../../../lib/format'
import { inspectionOutcomeLabel } from '../types/refunds'
import type { PendingRefund, InspectionOutcome } from '../types/refunds'

interface PendingRefundsTableProps {
  refunds: PendingRefund[]
  onReview: (refund: PendingRefund) => void
}

const OUTCOME_TONE: Record<InspectionOutcome, BadgeTone> = {
  good: 'positive',
  damaged: 'pending',
  missing_parts: 'danger',
}

const COLUMNS = [
  'Refund',
  'Item',
  'Amount',
  'Inspection',
  'Inspected',
  'Action',
] as const

/**
 * Table of refunds pending analyst approval. Each row opens a decision
 * detail view. Falls back to an empty state when the queue is clear.
 */
export function PendingRefundsTable({
  refunds,
  onReview,
}: PendingRefundsTableProps) {
  return (
    <Card>
      <CardHeader
        title="Pending approvals"
        description="Refunds awaiting your approve or reject decision."
        action={<Badge tone="neutral">{refunds.length} pending</Badge>}
      />

      {refunds.length === 0 ? (
        <div className="p-5">
          <EmptyState
            title="All caught up"
            message="There are no refunds waiting for approval right now."
          />
        </div>
      ) : (
        <Table>
          <TableHead columns={COLUMNS} alignLastRight />
          <TableBody>
            {refunds.map((refund) => (
              <TableRow key={refund.id}>
                <TableCell mono strong>
                  {refund.id}
                </TableCell>
                <TableCell>
                  <span className="font-medium text-ink-800">
                    {refund.itemName}
                  </span>
                  <span className="mt-0.5 block text-xs text-ink-400">
                    {refund.orderId} · {refund.customerName}
                  </span>
                </TableCell>
                <TableCell strong>{formatCurrency(refund.amount)}</TableCell>
                <TableCell>
                  <Badge tone={OUTCOME_TONE[refund.outcome]}>
                    {inspectionOutcomeLabel(refund.outcome)}
                  </Badge>
                </TableCell>
                <TableCell>{formatDate(refund.inspectedAt)}</TableCell>
                <TableCell right>
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => onReview(refund)}
                  >
                    Review
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </Card>
  )
}
