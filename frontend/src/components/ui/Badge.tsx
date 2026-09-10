import type { ReactNode } from 'react'

/**
 * Semantic status tones. Each maps to a soft, muted background with a
 * matching border + text color — never a solid bright fill.
 */
export type BadgeTone =
  | 'neutral'
  | 'positive'
  | 'pending'
  | 'info'
  | 'danger'
  // Back-compat aliases used across dashboards.
  | 'accent'
  | 'success'
  | 'warning'

/** Compact size variants. 'sm' is used in dense table cells. */
export type BadgeSize = 'sm' | 'md'

interface BadgeProps {
  children: ReactNode
  tone?: BadgeTone
  /** Show a small leading status dot. */
  dot?: boolean
  /** Defaults to 'md'. 'sm' reduces padding/text size for dense layouts. */
  size?: BadgeSize
}

const SIZE_CLASSES: Record<BadgeSize, string> = {
  sm: 'px-2 py-0.5 text-[11px]',
  md: 'px-2.5 py-0.5 text-xs',
}

const TONE_CLASSES: Record<BadgeTone, string> = {
  neutral:
    'bg-status-neutral-bg border-status-neutral-border text-status-neutral-text',
  positive:
    'bg-status-positive-bg border-status-positive-border text-status-positive-text',
  pending:
    'bg-status-pending-bg border-status-pending-border text-status-pending-text',
  info: 'bg-status-info-bg border-status-info-border text-status-info-text',
  danger:
    'bg-status-danger-bg border-status-danger-border text-status-danger-text',
  // Aliases
  accent:
    'bg-status-info-bg border-status-info-border text-status-info-text',
  success:
    'bg-status-positive-bg border-status-positive-border text-status-positive-text',
  warning:
    'bg-status-pending-bg border-status-pending-border text-status-pending-text',
}

const DOT_CLASSES: Record<BadgeTone, string> = {
  neutral: 'bg-status-neutral-text',
  positive: 'bg-status-positive-text',
  pending: 'bg-status-pending-text',
  info: 'bg-status-info-text',
  danger: 'bg-status-danger-text',
  accent: 'bg-status-info-text',
  success: 'bg-status-positive-text',
  warning: 'bg-status-pending-text',
}

/**
 * Compact status pill. Uses the cohesive muted status palette so
 * Pending / Approved / Paid / Failed etc. read as calm, professional
 * states rather than loud fills.
 */
export function Badge({ children, tone = 'neutral', dot = false, size = 'md' }: BadgeProps) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border font-medium ${SIZE_CLASSES[size]} ${TONE_CLASSES[tone]}`}
    >
      {dot ? (
        <span
          className={`h-1.5 w-1.5 rounded-full ${DOT_CLASSES[tone]}`}
          aria-hidden="true"
        />
      ) : null}
      {children}
    </span>
  )
}
