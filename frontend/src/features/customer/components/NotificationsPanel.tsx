import { Card, CardHeader } from '../../../components/ui/Card'
import { formatDate } from '../../../lib/format'
import type { LifecycleNotification } from '../services/notificationService'

interface NotificationsPanelProps {
  notifications: LifecycleNotification[]
}

/**
 * Customer-facing list of lifecycle messages recorded by the notification service.
 */
export function NotificationsPanel({ notifications }: NotificationsPanelProps) {
  return (
    <Card>
      <CardHeader
        title="Notifications"
        description="Messages generated from your return and refund events."
      />
      {notifications.length === 0 ? (
        <p className="px-5 py-4 text-sm text-ink-500">
          No notifications yet. They appear when a return is created, inspected, or decided.
        </p>
      ) : (
        <ul className="divide-y divide-ink-100">
          {notifications.map((item) => (
            <li key={item.id} className="space-y-1 px-5 py-3">
              <p className="text-sm font-semibold text-ink-800">{item.title}</p>
              <p className="text-sm text-ink-600">{item.message}</p>
              <p className="text-xs text-ink-400">
                {item.type} · {formatDate(item.createdAt)}
              </p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}
