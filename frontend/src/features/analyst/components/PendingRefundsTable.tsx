import { useRef, useState } from 'react'
import { createPortal } from 'react-dom'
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
import type { PendingRefund, InspectionOutcome, RiskBand } from '../types/refunds'

interface PendingRefundsTableProps {
  refunds: PendingRefund[]
  onReview: (refund: PendingRefund) => void
}

const OUTCOME_TONE: Record<InspectionOutcome, BadgeTone> = {
  good: 'positive',
  damaged: 'pending',
  missing_parts: 'danger',
}

const RISK_TONE: Record<RiskBand, BadgeTone> = {
  LOW: 'positive',
  MEDIUM: 'pending',
  HIGH: 'danger',
  UNSCORED: 'neutral',
}

const COLUMNS = [
  'Refund',
  'Item',
  'Amount',
  'Inspection',
  'Inspected',
  'Action',
] as const

function factorRaisesRisk(factor: string): boolean {
  return factor.includes('(increases risk)')
}

function riskSummary(
  riskBand: RiskBand,
  score: number | null | undefined,
  raisedCount: number,
  loweredCount: number,
): string {
  if (score == null || riskBand === 'UNSCORED') {
    return 'A risk score could not be calculated for this return.'
  }

  const raisedDescription = `${raisedCount} strong signal${raisedCount === 1 ? '' : 's'} raised the score`
  const loweredDescription = `${loweredCount} strong signal${loweredCount === 1 ? '' : 's'} lowered the score`

  switch (riskBand) {
    case 'LOW':
      return loweredCount > 0
        ? `Low risk because ${loweredDescription} for this return.`
        : 'Low risk because the strongest signals did not indicate a material concern.'
    case 'MEDIUM':
      if (raisedCount > 0 && loweredCount > 0) {
        return `Medium risk: ${raisedDescription}, while ${loweredDescription}. Review both before deciding.`
      }
      return raisedCount > 0
        ? `Medium risk because ${raisedDescription} for this return.`
        : 'Medium risk: the return has signals worth checking before a decision.'
    case 'HIGH':
      return raisedCount > 0
        ? `High risk because ${raisedDescription} for this return.`
        : 'High risk: the overall assessment found strong indicators that need review.'
    default:
      return 'A risk score could not be calculated for this return.'
  }
}

function plainLanguageFactor(factor: string): string {
  const increasesRisk = factorRaisesRisk(factor)
  const label = factor.replace(/\s*\((increases|reduces) risk\)\s*/i, '').toLowerCase()

  if (label.includes('recent customer return count')) {
    return 'There have been recent return requests for this customer.'
  }
  if (label.includes('amount versus category average')) {
    return 'The refund amount is unusual for this type of item.'
  }
  if (label.includes('refund amount')) {
    return 'The refund amount influenced this assessment.'
  }
  if (label.includes('extreme delivery timing')) {
    return 'The return timing is unusual compared with delivery.'
  }
  if (label.includes('days since delivery')) {
    return 'The time between delivery and the return request influenced this assessment.'
  }
  if (label.includes('reason specificity')) {
    return increasesRisk
      ? 'The return reason has limited detail.'
      : 'The return reason provides useful detail.'
  }
  if (label.includes('damaged inspection condition')) {
    return 'The item was recorded as damaged during inspection.'
  }
  if (label.includes('missing-parts inspection condition')) {
    return 'The item was recorded with missing parts during inspection.'
  }
  if (label.includes('good inspection condition')) {
    return 'The item was recorded in good condition during inspection.'
  }

  return factor.replace(/\s*\((increases|reduces) risk\)\s*/i, '')
}

/**
 * The popover is portalled to the document body so it cannot increase the
 * scrollable width or height of the table containing its trigger.
 */
function RiskBadge({ refund }: { refund: PendingRefund }) {
  const triggerRef = useRef<HTMLButtonElement>(null)
  const [hovered, setHovered] = useState(false)
  const [pinned, setPinned] = useState(false)
  const [position, setPosition] = useState<{ top: number; left: number } | null>(null)
  const riskBand = refund.riskBand ?? 'UNSCORED'
  const score = refund.riskScore
  const scoreLabel = score != null ? `${score.toFixed(1)} / 100` : 'Not available'
  const factors = refund.riskFactors ?? []
  const raisedFactors = factors.filter(factorRaisesRisk)
  const loweredFactors = factors.filter((factor) => !factorRaisesRisk(factor))
  const summary = riskSummary(riskBand, score, raisedFactors.length, loweredFactors.length)
  const open = hovered || pinned

  const placePopover = () => {
    const rect = triggerRef.current?.getBoundingClientRect()
    if (!rect) return

    setPosition({
      top: Math.max(12, Math.min(rect.bottom + 8, window.innerHeight - 300)),
      left: Math.max(12, Math.min(rect.left, window.innerWidth - 300)),
    })
  }

  const showOnHover = () => {
    placePopover()
    setHovered(true)
  }

  return (
    <div className="inline-flex">
      <button
        ref={triggerRef}
        type="button"
        className="rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-accent-500 focus-visible:ring-offset-2"
        aria-expanded={open}
        aria-label={`Risk: ${riskBand.toLowerCase()}. Show risk details.`}
        onClick={() => {
          placePopover()
          setPinned((isPinned) => !isPinned)
        }}
        onMouseEnter={showOnHover}
        onMouseLeave={() => setHovered(false)}
        onFocus={showOnHover}
        onBlur={() => setHovered(false)}
      >
        <Badge tone={RISK_TONE[riskBand]} size="sm" dot>
          {riskBand === 'UNSCORED' ? 'Unscored' : riskBand[0] + riskBand.slice(1).toLowerCase()}
        </Badge>
      </button>

      {open && position
        ? createPortal(
            <div
              role="tooltip"
              style={{ top: position.top, left: position.left }}
              className="fixed z-50 w-72 break-words rounded-lg border border-ink-200 bg-white p-3 text-left text-xs shadow-lg"
            >
              <p className="font-semibold text-ink-800">Risk assessment</p>
              <p className="mt-1 font-medium text-ink-700">Score: {scoreLabel}</p>
              <p className="mt-1 leading-relaxed text-ink-500">{summary}</p>
              {raisedFactors.length > 0 ? (
                <div className="mt-3">
                  <p className="font-medium text-status-danger-text">What raised the score</p>
                  <ul className="mt-1 list-disc space-y-1 pl-4 text-ink-500">
                    {raisedFactors.map((factor) => <li key={factor}>{plainLanguageFactor(factor)}</li>)}
                  </ul>
                </div>
              ) : null}
              {loweredFactors.length > 0 ? (
                <div className="mt-3">
                  <p className="font-medium text-status-positive-text">What lowered the score</p>
                  <ul className="mt-1 list-disc space-y-1 pl-4 text-ink-500">
                    {loweredFactors.map((factor) => <li key={factor}>{plainLanguageFactor(factor)}</li>)}
                  </ul>
                </div>
              ) : null}
              {factors.length === 0 ? (
                <p className="mt-3 text-ink-500">No specific reasons are available.</p>
              ) : null}
            </div>,
            document.body,
          )
        : null}
    </div>
  )
}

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
                  <section className="mt-2 flex items-center gap-2" aria-label="Risk">
                    <span className="text-[11px] font-semibold uppercase tracking-wide text-ink-400">
                      Risk
                    </span>
                    <RiskBadge refund={refund} />
                  </section>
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
