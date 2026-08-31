import { NOTIFICATION_API_BASE } from '../../../config/api'

export interface LifecycleNotification {
  id: string
  returnRequestId: string
  recipient: string
  channel: string
  type: string
  title: string
  message: string
  status: string
  createdAt: string
  read: boolean
}

export async function fetchNotifications(
  returnRequestId?: string,
): Promise<LifecycleNotification[]> {
  const url = returnRequestId
    ? `${NOTIFICATION_API_BASE}/return/${encodeURIComponent(returnRequestId)}`
    : NOTIFICATION_API_BASE

  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Failed to load notifications (${response.status})`)
  }

  return (await response.json()) as LifecycleNotification[]
}
