import { useCallback, useEffect, useState } from 'react'
import {
  fetchCustomerDashboard,
  submitReturnRequest,
} from '../services/customerService'
import {
  fetchNotifications,
  type LifecycleNotification,
} from '../services/notificationService'
import type { Order, ReturnRequest, SubmitReturnDraft } from '../types/returns'

type Status = 'idle' | 'loading' | 'success' | 'error'

interface CustomerDashboardState {
  status: Status
  orders: Order[]
  returns: ReturnRequest[]
  notifications: LifecycleNotification[]
  error: string | null
  /** True while a return submission is in flight. */
  submitting: boolean
  /** Error from the last submission attempt, if any. */
  submitError: string | null
  reload: () => void
  submitReturn: (draft: SubmitReturnDraft) => Promise<boolean>
  clearSubmitError: () => void
}

/**
 * Encapsulates all async state for the customer dashboard: initial load
 * (loading / error / success) and return submission (submitting /
 * submitError). Keeps CustomerPage declarative and testable.
 */
export function useCustomerDashboard(): CustomerDashboardState {
  const [status, setStatus] = useState<Status>('loading')
  const [orders, setOrders] = useState<Order[]>([])
  const [returns, setReturns] = useState<ReturnRequest[]>([])
  const [notifications, setNotifications] = useState<LifecycleNotification[]>([])
  const [error, setError] = useState<string | null>(null)

  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState<string | null>(null)

  // Bumping this token re-triggers the fetch effect (used by "retry").
  const [loadToken, setLoadToken] = useState(0)

  useEffect(() => {
    let cancelled = false

    async function loadSideChannels(returnList: ReturnRequest[]) {
      const notes = await fetchNotifications().catch(() => [] as LifecycleNotification[])

      if (cancelled) return
      setNotifications(notes)
    }

    async function run() {
      try {
        const data = await fetchCustomerDashboard()
        if (cancelled) return
        setOrders(data.orders)
        setReturns(data.returns)
        setStatus('success')
        await loadSideChannels(data.returns)
      } catch (err) {
        if (cancelled) return
        setError(
          err instanceof Error ? err.message : 'Failed to load your dashboard.',
        )
        setStatus('error')
      }
    }

    void run()
    return () => {
      cancelled = true
    }
  }, [loadToken])

  /** Explicit reload for the retry action — resets to the loading state. */
  const reload = useCallback(() => {
    setStatus('loading')
    setError(null)
    setLoadToken((t) => t + 1)
  }, [])

  const submitReturn = useCallback(
    async (draft: SubmitReturnDraft): Promise<boolean> => {
      setSubmitting(true)
      setSubmitError(null)
      try {
        const created = await submitReturnRequest({
          orderId: draft.order.id,
          itemId: draft.item.id,
          itemName: draft.item.name,
          reason: draft.reason,
          amount: draft.item.price,
          simulateFailure: draft.simulateFailure,
        })
        setReturns((prev) => [created, ...prev])
        void fetchNotifications(created.id)
          .then((notes) => {
            setNotifications((prev) => [...notes, ...prev])
          })
          .catch(() => undefined)
        return true
      } catch (err) {
        setSubmitError(
          err instanceof Error
            ? err.message
            : 'We could not submit your return request.',
        )
        return false
      } finally {
        setSubmitting(false)
      }
    },
    [],
  )

  const clearSubmitError = useCallback(() => setSubmitError(null), [])

  return {
    status,
    orders,
    returns,
    notifications,
    error,
    submitting,
    submitError,
    reload,
    submitReturn,
    clearSubmitError,
  }
}
