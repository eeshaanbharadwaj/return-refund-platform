import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { NotificationBell } from '../components/ui/NotificationBell'
import { LoadingState, ErrorState } from '../components/common/StateViews'
import { OrderHistory } from '../features/customer/components/OrderHistory'
import { ActiveReturns } from '../features/customer/components/ActiveReturns'
import { ReturnRequestForm } from '../features/customer/components/ReturnRequestForm'
import { useCustomerDashboard } from '../features/customer/hooks/useCustomerDashboard'
import type {
  Order,
  OrderItem,
  SubmitReturnDraft,
} from '../features/customer/types/returns'

/**
 * Customer dashboard: past order history, a guided "request return" flow
 * and lifecycle tracking for active returns. Handles loading, error and
 * empty states end-to-end against a mock service.
 */
export default function CustomerPage() {
  const {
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
  } = useCustomerDashboard()

  const [formOpen, setFormOpen] = useState(false)
  const [preselect, setPreselect] = useState<{
    order: Order
    item: OrderItem
  } | null>(null)

  const openForm = (order?: Order, item?: OrderItem) => {
    setPreselect(order && item ? { order, item } : null)
    clearSubmitError()
    setFormOpen(true)
  }

  const closeForm = () => {
    setFormOpen(false)
    setPreselect(null)
    clearSubmitError()
  }

  const handleSubmit = async (draft: SubmitReturnDraft) => {
    const ok = await submitReturn(draft)
    if (ok) closeForm()
  }

  return (
    <section className="space-y-6">
      {/* Page header */}
      <header className="flex flex-wrap items-start justify-between gap-3">
        <div className="space-y-1">
          <h1 className="text-2xl font-semibold tracking-tight text-ink-900">
            Returns &amp; Refunds
          </h1>
          <p className="text-sm text-ink-500">
            Request a return and track it through to your refund.
          </p>
        </div>
        {status === 'success' ? (
          <div className="flex items-center gap-2">
            <NotificationBell notifications={notifications} />
            <Button onClick={() => openForm()}>Request return</Button>
          </div>
        ) : null}
      </header>

      {status === 'loading' ? <LoadingState /> : null}

      {status === 'error' ? (
        <ErrorState
          title="Couldn’t load your dashboard"
          message={error ?? 'An unexpected error occurred.'}
          onRetry={reload}
        />
      ) : null}

      {status === 'success' ? (
        <div className="grid gap-6 lg:grid-cols-5">
          <div className="space-y-6 lg:col-span-3">
            <ActiveReturns returns={returns} />
          </div>
          <div className="space-y-6 lg:col-span-2">
            <OrderHistory orders={orders} onRequestReturn={openForm} />
          </div>
        </div>
      ) : null}

      {formOpen ? (
        <ReturnRequestForm
          key={preselect ? `${preselect.order.id}:${preselect.item.id}` : 'blank'}
          orders={orders}
          preselect={preselect}
          submitting={submitting}
          error={submitError}
          onSubmit={handleSubmit}
          onClose={closeForm}
        />
      ) : null}
    </section>
  )
}
