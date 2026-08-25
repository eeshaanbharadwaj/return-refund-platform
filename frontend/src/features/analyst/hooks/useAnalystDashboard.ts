import { useCallback, useEffect, useState } from 'react'
import {
  fetchAnalystDashboard,
  submitRefundDecision,
} from '../services/analystService'
import type {
  PendingRefund,
  ReconciliationEntry,
  RefundDecisionInput,
} from '../types/refunds'

type Status = 'loading' | 'success' | 'error'

interface AnalystDashboardState {
  status: Status
  pending: PendingRefund[]
  reconciliation: ReconciliationEntry[]
  error: string | null
  reload: () => void
  /** Approve/reject a pending refund; removes it from the queue and
   *  appends the resulting entry to the reconciliation ledger. */
  decideRefund: (input: RefundDecisionInput) => Promise<boolean>
}

/**
 * Encapsulates async load state for the analyst dashboard plus the local
 * mutation that resolves a pending refund. Mirrors the shared hook
 * conventions (status machine + cancellation guard).
 */
export function useAnalystDashboard(): AnalystDashboardState {
  const [status, setStatus] = useState<Status>('loading')
  const [pending, setPending] = useState<PendingRefund[]>([])
  const [reconciliation, setReconciliation] = useState<ReconciliationEntry[]>(
    [],
  )
  const [error, setError] = useState<string | null>(null)
  const [loadToken, setLoadToken] = useState(0)

  useEffect(() => {
    let cancelled = false

    async function run() {
      try {
        const data = await fetchAnalystDashboard()
        if (cancelled) return
        setPending(data.pending)
        setReconciliation(data.reconciliation)
        setStatus('success')
      } catch (err) {
        if (cancelled) return
        setError(
          err instanceof Error
            ? err.message
            : 'Failed to load the analyst dashboard.',
        )
        setStatus('error')
      }
    }

    void run()
    return () => {
      cancelled = true
    }
  }, [loadToken])

  const reload = useCallback(() => {
    setStatus('loading')
    setError(null)
    setLoadToken((t) => t + 1)
  }, [])

  const decideRefund = useCallback(
    async (input: RefundDecisionInput): Promise<boolean> => {
      try {
        await submitRefundDecision(input)
        setLoadToken((t) => t + 1)
        return true
      } catch (err) {
        setError(
          err instanceof Error
            ? err.message
            : 'Failed to submit the refund decision.',
        )
        return false
      }
    },
    [],
  )

  return {
    status,
    pending,
    reconciliation,
    error,
    reload,
    decideRefund,
  }
}
