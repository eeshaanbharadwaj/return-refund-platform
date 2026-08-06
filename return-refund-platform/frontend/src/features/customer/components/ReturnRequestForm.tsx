import { useMemo, useState } from 'react'
import { Button } from '../../../components/ui/Button'
import { formatCurrency } from '../../../lib/format'
import { RETURN_REASONS } from '../types/returns'
import type {
  Order,
  OrderItem,
  ReturnReason,
  SubmitReturnDraft,
} from '../types/returns'

interface ReturnRequestFormProps {
  orders: Order[]
  /** Preselected order+item when opened from the order list. */
  preselect?: { order: Order; item: OrderItem } | null
  submitting: boolean
  /** Submission error message, if the last attempt failed. */
  error: string | null
  onSubmit: (draft: SubmitReturnDraft) => void
  onClose: () => void
}

/**
 * Modal wizard for requesting a return: pick order -> item -> reason ->
 * submit. Surfaces the submitting (loading) state on the action button
 * and an inline error state when submission fails.
 */
export function ReturnRequestForm({
  orders,
  preselect,
  submitting,
  error,
  onSubmit,
  onClose,
}: ReturnRequestFormProps) {
  // Initialise directly from the preselection. The parent remounts this
  // component (via `key`) whenever the preselection changes, so no effect
  // is needed to keep local state in sync.
  const [orderId, setOrderId] = useState(preselect?.order.id ?? '')
  const [itemId, setItemId] = useState(preselect?.item.id ?? '')
  const [reason, setReason] = useState<ReturnReason | ''>('')
  const [simulateFailure, setSimulateFailure] = useState(false)

  const selectedOrder = useMemo(
    () => orders.find((o) => o.id === orderId) ?? null,
    [orders, orderId],
  )
  const selectedItem = useMemo(
    () => selectedOrder?.items.find((i) => i.id === itemId) ?? null,
    [selectedOrder, itemId],
  )

  const canSubmit = Boolean(selectedOrder && selectedItem && reason)

  const handleOrderChange = (nextOrderId: string) => {
    setOrderId(nextOrderId)
    setItemId('') // reset item when order changes
  }

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    if (!selectedOrder || !selectedItem || !reason) return
    onSubmit({
      order: selectedOrder,
      item: selectedItem,
      reason,
      simulateFailure,
    })
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-ink-900/40 p-0 sm:items-center sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-labelledby="return-form-title"
    >
      <div className="w-full max-w-lg rounded-t-xl border border-ink-200 bg-white shadow-card-hover sm:rounded-xl">
        {/* Header */}
        <div className="flex items-start justify-between gap-4 border-b border-ink-200 px-5 py-4">
          <div className="space-y-1">
            <h2
              id="return-form-title"
              className="text-sm font-semibold tracking-tight text-ink-900"
            >
              Request a return
            </h2>
            <p className="text-xs leading-relaxed text-ink-500">
              Select the order, item and a reason for your return.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="rounded-md p-1 text-ink-400 transition-colors duration-150 hover:bg-ink-100 hover:text-ink-700"
          >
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
              <path d="M18 6 6 18M6 6l12 12" />
            </svg>
          </button>
        </div>

        {/* Body */}
        <form onSubmit={handleSubmit} className="space-y-4 px-5 py-5">
          {/* Order */}
          <div className="space-y-1.5">
            <label
              htmlFor="return-order"
              className="block text-sm font-medium text-ink-700"
            >
              Order
            </label>
            <select
              id="return-order"
              value={orderId}
              onChange={(e) => handleOrderChange(e.target.value)}
              className="w-full rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm font-medium text-ink-800 transition-colors duration-150 hover:border-ink-300 focus:border-accent-500"
            >
              <option value="" disabled>
                Select an order…
              </option>
              {orders.map((order) => (
                <option key={order.id} value={order.id}>
                  {order.id}
                </option>
              ))}
            </select>
          </div>

          {/* Item */}
          <div className="space-y-1.5">
            <label
              htmlFor="return-item"
              className="block text-sm font-medium text-ink-700"
            >
              Item
            </label>
            <select
              id="return-item"
              value={itemId}
              onChange={(e) => setItemId(e.target.value)}
              disabled={!selectedOrder}
              className="w-full rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm font-medium text-ink-800 transition-colors duration-150 hover:border-ink-300 focus:border-accent-500 disabled:cursor-not-allowed disabled:border-ink-200 disabled:bg-ink-50 disabled:text-ink-400 disabled:hover:border-ink-200"
            >
              <option value="" disabled>
                {selectedOrder ? 'Select an item…' : 'Choose an order first'}
              </option>
              {selectedOrder?.items.map((item) => (
                <option key={item.id} value={item.id}>
                  {item.name} — {formatCurrency(item.price)}
                </option>
              ))}
            </select>
          </div>

          {/* Reason */}
          <div className="space-y-1.5">
            <label
              htmlFor="return-reason"
              className="block text-sm font-medium text-ink-700"
            >
              Reason
            </label>
            <select
              id="return-reason"
              value={reason}
              onChange={(e) => setReason(e.target.value as ReturnReason)}
              className="w-full rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm font-medium text-ink-800 transition-colors duration-150 hover:border-ink-300 focus:border-accent-500"
            >
              <option value="" disabled>
                Select a reason…
              </option>
              {RETURN_REASONS.map((r) => (
                <option key={r.value} value={r.value}>
                  {r.label}
                </option>
              ))}
            </select>
          </div>

          {/* Demo-only failure toggle */}
          <label className="flex cursor-pointer items-center gap-2 text-xs font-medium text-ink-500 transition-colors hover:text-ink-700">
            <input
              type="checkbox"
              checked={simulateFailure}
              onChange={(e) => setSimulateFailure(e.target.checked)}
              className="h-3.5 w-3.5 rounded border-ink-300 text-accent-600 focus:ring-accent-500"
            />
            Simulate a submission failure (demo)
          </label>

          {/* Error state */}
          {error ? (
            <div
              role="alert"
              className="flex items-start gap-2 rounded-lg border border-status-danger-border bg-status-danger-bg px-3 py-2.5 text-sm font-medium text-status-danger-text"
            >
              <svg
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.75"
                strokeLinecap="round"
                strokeLinejoin="round"
                className="mt-0.5 shrink-0"
                aria-hidden="true"
              >
                <circle cx="12" cy="12" r="10" />
                <path d="M12 8v4M12 16h.01" />
              </svg>
              <span>{error}</span>
            </div>
          ) : null}

          {/* Actions */}
          <div className="flex items-center justify-end gap-2 pt-1">
            <Button type="button" variant="secondary" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" loading={submitting} disabled={!canSubmit}>
              {submitting ? 'Submitting…' : 'Submit return'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
