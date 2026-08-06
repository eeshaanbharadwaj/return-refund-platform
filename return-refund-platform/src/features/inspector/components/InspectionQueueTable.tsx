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
import {
  inspectionStatusLabel,
  conditionLabel,
} from '../types/inspection'
import type { InspectionItem, InspectionStatus } from '../types/inspection'

interface InspectionQueueTableProps {
  items: InspectionItem[]
  onInspect: (item: InspectionItem) => void
}

const STATUS_TONE: Record<InspectionStatus, BadgeTone> = {
  awaiting_receipt: 'pending',
  awaiting_inspection: 'info',
  inspected: 'positive',
}

const COLUMNS = [
  'Return',
  'Item',
  'Customer',
  'Requested',
  'Status',
  'Action',
] as const

/**
 * Table of returns awaiting receipt/inspection. Each row exposes an
 * inspect action; inspected rows show their recorded condition instead.
 */
export function InspectionQueueTable({
  items,
  onInspect,
}: InspectionQueueTableProps) {
  const pending = items.filter((i) => i.status !== 'inspected').length

  return (
    <Card>
      <CardHeader
        title="Inspection queue"
        description="Returned items awaiting receipt and condition grading."
        action={<Badge tone="neutral">{pending} pending</Badge>}
      />

      {items.length === 0 ? (
        <div className="p-5">
          <EmptyState
            title="Queue is clear"
            message="There are no returns awaiting inspection right now."
          />
        </div>
      ) : (
        <Table>
          <TableHead columns={COLUMNS} alignLastRight />
          <TableBody>
            {items.map((item) => (
              <TableRow key={item.id}>
                <TableCell mono strong>
                  {item.id}
                </TableCell>
                <TableCell>
                  <span className="font-medium text-ink-800">
                    {item.itemName}
                  </span>
                  <span className="mt-0.5 block text-xs text-ink-400">
                    {item.orderId} · {formatCurrency(item.amount)}
                  </span>
                </TableCell>
                <TableCell>{item.customerName}</TableCell>
                <TableCell>{formatDate(item.requestedAt)}</TableCell>
                <TableCell>
                  <Badge tone={STATUS_TONE[item.status]} dot>
                    {inspectionStatusLabel(item.status)}
                  </Badge>
                </TableCell>
                <TableCell right>
                  {item.status === 'inspected' ? (
                    <span className="text-xs font-medium text-ink-500">
                      {conditionLabel(item.condition!)}
                    </span>
                  ) : (
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => onInspect(item)}
                    >
                      Inspect
                    </Button>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </Card>
  )
}
