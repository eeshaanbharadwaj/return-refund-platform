import { Card, CardHeader } from '../../../components/ui/Card'
import { Button } from '../../../components/ui/Button'
import { Badge } from '../../../components/ui/Badge'
import { formatCurrency, formatDate } from '../../../lib/format'
import type { Order, OrderItem } from '../types/returns'

interface OrderHistoryProps {
  orders: Order[]
  /** Start a return for a specific item. */
  onRequestReturn: (order: Order, item: OrderItem) => void
}

/**
 * Past order history grouped by order, each listing its line items with
 * a per-item "Request return" action.
 */
export function OrderHistory({ orders, onRequestReturn }: OrderHistoryProps) {
  return (
    <Card>
      <CardHeader
        title="Order history"
        description="Your past orders and the items you can return."
        action={<Badge tone="neutral">{orders.length} orders</Badge>}
      />
      <ul className="divide-y divide-ink-100">
        {orders.map((order) => (
          <li key={order.id} className="px-5 py-4">
            {/* Order meta row */}
            <div className="mb-3 flex flex-wrap items-center gap-x-2 gap-y-1">
              <span className="font-mono text-xs font-semibold text-ink-800">
                {order.id}
              </span>
              <span className="text-ink-300" aria-hidden="true">
                ·
              </span>
              <span className="text-xs font-medium text-ink-500">
                {formatDate(order.date)}
              </span>
            </div>

            {/* Line items — consistent 56px row height */}
            <ul className="space-y-1.5">
              {order.items.map((item) => (
                <li
                  key={item.id}
                  className="flex min-h-14 items-center justify-between gap-4 rounded-lg border border-ink-100 bg-ink-50/40 px-3.5 py-2.5 transition-colors duration-150 hover:border-ink-200 hover:bg-ink-50"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-medium text-ink-800">
                      {item.name}
                    </p>
                    <p className="mt-0.5 text-sm font-semibold tabular-nums text-ink-900">
                      {formatCurrency(item.price)}
                    </p>
                  </div>
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => onRequestReturn(order, item)}
                  >
                    Request return
                  </Button>
                </li>
              ))}
            </ul>
          </li>
        ))}
      </ul>
    </Card>
  )
}
