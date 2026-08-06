import { useCallback, useEffect, useState } from 'react'
import { fetchInspectionQueue } from '../services/inspectorService'
import type { InspectionItem, InspectionResult } from '../types/inspection'

type Status = 'loading' | 'success' | 'error'

interface InspectionQueueState {
  status: Status
  items: InspectionItem[]
  error: string | null
  reload: () => void
  /** Record condition + disposition and mark the item inspected. */
  recordInspection: (result: InspectionResult) => void
}

/**
 * Encapsulates async load state for the inspection queue and the local
 * mutation that records an inspection outcome. Mirrors the customer
 * dashboard hook conventions (status machine + cancellation guard).
 */
export function useInspectionQueue(): InspectionQueueState {
  const [status, setStatus] = useState<Status>('loading')
  const [items, setItems] = useState<InspectionItem[]>([])
  const [error, setError] = useState<string | null>(null)
  const [loadToken, setLoadToken] = useState(0)

  useEffect(() => {
    let cancelled = false

    async function run() {
      try {
        const data = await fetchInspectionQueue()
        if (cancelled) return
        setItems(data)
        setStatus('success')
      } catch (err) {
        if (cancelled) return
        setError(
          err instanceof Error
            ? err.message
            : 'Failed to load the inspection queue.',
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

  const recordInspection = useCallback((result: InspectionResult) => {
    setItems((prev) =>
      prev.map((item) =>
        item.id === result.id
          ? {
              ...item,
              status: 'inspected',
              condition: result.condition,
              disposition: result.disposition,
            }
          : item,
      ),
    )
  }, [])

  return { status, items, error, reload, recordInspection }
}
