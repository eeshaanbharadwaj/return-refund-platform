import { Card, CardHeader } from '../../../components/ui/Card'
import { Badge } from '../../../components/ui/Badge'
import type { BadgeTone } from '../../../components/ui/Badge'
import { EmptyState } from '../../../components/common/StateViews'
import { StatusTimeline } from './StatusTimeline'
import { formatCurrency, formatDate } from '../../../lib/format'
import { RETURN_STAGE_META } from '../types/returns'
import type { ReturnRequest, ReturnStage } from '../types/returns'
import { FeedbackForm } from '../../feedback/components/FeedbackForm'

interface ActiveReturnsProps {
  returns: ReturnRequest[]
}

function stageLabel(stage: ReturnStage): string {
  return RETURN_STAGE_META.find((s) => s.id === stage)?.label ?? stage
}

/** Map each lifecycle stage to a cohesive, muted status tone. */
const STAGE_TONE: Record<ReturnStage, BadgeTone> = {
  requested: 'pending',
  received: 'info',
  inspected: 'info',
  refund_approved: 'positive',
  refunded: 'positive',
}

/**
 * List of the customer's returns, each rendered with a lifecycle
 * timeline. Falls back to an empty state when there are none.
 */
export function ActiveReturns({ returns }: ActiveReturnsProps) {
  return (
    <Card>
      <CardHeader
        title="Your returns"
        description="Track each return through the refund lifecycle."
        action={
          returns.length > 0 ? (
            <Badge tone="neutral">{returns.length} active</Badge>
          ) : undefined
        }
      />

      {returns.length === 0 ? (
        <div className="p-5">
          <EmptyState
            title="No returns yet"
            message="When you request a return it will appear here so you can track its progress."
          />
        </div>
      ) : (
        <ul className="divide-y divide-ink-100">
          {returns.map((ret) => (
            <li
              key={ret.id}
              className="space-y-4 px-5 py-5 transition-colors duration-150 hover:bg-ink-50/40"
            >
              {/* Summary row: identity + value */}
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0 space-y-1">
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-ink-800">
                      {ret.id}
                    </span>
                    <Badge tone={STAGE_TONE[ret.stage]} dot>
                      {stageLabel(ret.stage)}
                    </Badge>
                  </div>
                  <p className="truncate text-sm font-medium text-ink-800">
                    {ret.itemName}
                  </p>
                  <p className="text-xs font-medium text-ink-500">
                    {ret.orderId} · Requested {formatDate(ret.requestedAt)}
                  </p>
                </div>
                <div className="text-right">
                  <p className="text-[10px] font-medium uppercase tracking-wide text-ink-400">
                    Refund
                  </p>
                  <p className="text-base font-semibold tabular-nums text-ink-900">
                    {formatCurrency(ret.amount)}
                  </p>
                </div>
              </div>

              {/* Lifecycle timeline */}
              <div className="rounded-lg border border-ink-100 bg-ink-50/50 p-4">
                <StatusTimeline current={ret.stage} />
              </div>

              {/* Feedback form - only shown when refund is completed */}
              <div className="flex items-center justify-between pt-2">
                <FeedbackForm returnRequest={ret} />
              </div>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}
