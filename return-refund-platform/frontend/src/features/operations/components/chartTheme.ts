/**
 * Chart color tokens mirrored from the design system (index.css @theme)
 * so Recharts visuals stay on-brand with the muted teal accent and the
 * cohesive status palette. Kept in one place for easy reuse.
 */
export const CHART_COLORS = {
  accent: '#0d9488', // accent-600 (muted teal)
  accentSoft: '#5eead4', // accent-300
  grid: '#e2e8f0', // ink-200
  axis: '#94a3b8', // ink-400
  positive: '#047857', // paid / approved
  pending: '#b45309', // pending
  info: '#1d4ed8', // approved (info)
  danger: '#b91c1c', // failed
} as const

/** Ordered palette for the refund-status breakdown (Pending/Approved/Paid/Failed). */
export const REFUND_STATUS_COLORS: Record<string, string> = {
  Pending: CHART_COLORS.pending,
  Approved: CHART_COLORS.info,
  Paid: CHART_COLORS.positive,
  Failed: CHART_COLORS.danger,
}
