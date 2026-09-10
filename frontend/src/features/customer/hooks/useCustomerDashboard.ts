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

    async function loadSideChannels() {
      // Notifications are a secondary/best-effort data source for this
      // dashboard: unlike orders/returns above, a failure here must not
      // block or error out the whole page (the customer can still see and
      // act on their orders/returns). We deliberately swallow the failure
      // into an empty list, but log it so it is not completely invisible
      // when diagnosing why notifications appear empty in production.
      const notes = await fetchNotifications().catch((err) => {
        console.warn('Failed to load lifecycle notifications:', err)
        return [] as LifecycleNotification[]
      })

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
        await loadSideChannels()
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
        // Best-effort, same rationale as loadSideChannels() above: the return
        // was already created successfully, so a notification-fetch failure
        // here must not surface as a submission error to the customer. Log
        // for observability instead of failing silently with no trace.
        void fetchNotifications(created.id)
          .then((notes) => {
            setNotifications((prev) => [...notes, ...prev])
          })
          .catch((err) => {
            console.warn('Failed to refresh notifications after return submission:', err)
          })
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
