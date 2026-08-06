import type { ReactNode } from 'react'
import { Button } from '../ui/Button'

/**
 * Shared presentational state views: loading, error and empty. Framework
 * for consistent async UX across every dashboard.
 */

interface StateShellProps {
  children: ReactNode
}

function StateShell({ children }: StateShellProps) {
  return (
    <div className="flex min-h-56 flex-col items-center justify-center rounded-xl border border-ink-200 bg-white p-10 text-center shadow-card">
      {children}
    </div>
  )
}

/** Animated skeleton block. */
function SkeletonRow() {
  return (
    <div className="flex items-center gap-4 rounded-lg border border-ink-100 p-4">
      <div className="h-9 w-9 shrink-0 animate-pulse rounded-md bg-ink-100" />
      <div className="flex-1 space-y-2">
        <div className="h-3 w-1/3 animate-pulse rounded bg-ink-100" />
        <div className="h-3 w-1/2 animate-pulse rounded bg-ink-100" />
      </div>
      <div className="h-6 w-16 animate-pulse rounded-full bg-ink-100" />
    </div>
  )
}

/** Loading state: a set of shimmering skeleton rows. */
export function LoadingState() {
  return (
    <div
      className="space-y-3 rounded-xl border border-ink-200 bg-white p-4 shadow-card"
      role="status"
      aria-live="polite"
      aria-busy="true"
    >
      <span className="sr-only">Loading your orders and returns…</span>
      <SkeletonRow />
      <SkeletonRow />
      <SkeletonRow />
    </div>
  )
}

interface ErrorStateProps {
  title?: string
  message: string
  onRetry?: () => void
}

/** Error state with an optional retry action. */
export function ErrorState({
  title = 'Something went wrong',
  message,
  onRetry,
}: ErrorStateProps) {
  return (
    <StateShell>
      <span className="mb-3 flex h-10 w-10 items-center justify-center rounded-lg border border-status-danger-border bg-status-danger-bg text-status-danger-text">
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.75"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M12 9v4M12 17h.01" />
          <path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0Z" />
        </svg>
      </span>
      <p className="text-sm font-semibold text-ink-900">{title}</p>
      <p className="mt-1 max-w-sm text-sm text-ink-500">{message}</p>
      {onRetry ? (
        <div className="mt-4">
          <Button variant="secondary" onClick={onRetry}>
            Try again
          </Button>
        </div>
      ) : null}
    </StateShell>
  )
}

interface EmptyStateProps {
  title: string
  message: string
  icon?: ReactNode
  action?: ReactNode
}

/** Empty state for when a collection has no items yet. */
export function EmptyState({ title, message, icon, action }: EmptyStateProps) {
  return (
    <StateShell>
      <span className="mb-3 flex h-10 w-10 items-center justify-center rounded-lg border border-ink-200 bg-ink-50 text-ink-400">
        {icon ?? (
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.75"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
          >
            <path d="M21 8v13H3V8M1 3h22v5H1zM10 12h4" />
          </svg>
        )}
      </span>
      <p className="text-sm font-semibold text-ink-800">{title}</p>
      <p className="mt-1 max-w-sm text-sm text-ink-500">{message}</p>
      {action ? <div className="mt-4">{action}</div> : null}
    </StateShell>
  )
}
