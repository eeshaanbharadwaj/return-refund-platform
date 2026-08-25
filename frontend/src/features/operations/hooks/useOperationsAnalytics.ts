import { useCallback, useEffect, useState } from 'react'
import { fetchOperationsAnalytics } from '../services/operationsService'
import type { OperationsAnalytics } from '../types/operations'

type Status = 'loading' | 'success' | 'error'

interface OperationsAnalyticsState {
  status: Status
  data: OperationsAnalytics | null
  error: string | null
  reload: () => void
}

/**
 * Encapsulates async load state for the operations analytics payload.
 * Mirrors the shared hook conventions (status machine + cancellation
 * guard so setState only runs post-await).
 */
export function useOperationsAnalytics(): OperationsAnalyticsState {
  const [status, setStatus] = useState<Status>('loading')
  const [data, setData] = useState<OperationsAnalytics | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loadToken, setLoadToken] = useState(0)

  useEffect(() => {
    let cancelled = false

    async function run() {
      try {
        const result = await fetchOperationsAnalytics()
        if (cancelled) return
        setData(result)
        setStatus('success')
      } catch (err) {
        if (cancelled) return
        setError(
          err instanceof Error
            ? err.message
            : 'Failed to load operations analytics.',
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

  return { status, data, error, reload }
}
