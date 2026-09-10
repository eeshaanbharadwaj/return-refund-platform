import { useState, useRef, useEffect } from 'react'
import { formatDate } from '../../lib/format'
import type { LifecycleNotification } from '../../features/customer/services/notificationService'

interface NotificationBellProps {
  notifications: LifecycleNotification[]
}

/**
 * Notification bell icon with dropdown panel for customer notifications.
 * Shows unread count and displays notifications in a dropdown when clicked.
 */
export function NotificationBell({ notifications }: NotificationBellProps) {
  const [isOpen, setIsOpen] = useState(false)
  const dropdownRef = useRef<HTMLDivElement>(null)

  // Close dropdown when clicking outside
  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false)
      }
    }

    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside)
    }

    return () => {
      document.removeEventListener('mousedown', handleClickOutside)
    }
  }, [isOpen])

  const unreadCount = notifications.length

  return (
    <div className="relative" ref={dropdownRef}>
      {/* Bell button */}
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        className="relative rounded-lg border border-ink-200 bg-white p-2 text-ink-600 transition-colors duration-150 hover:border-ink-300 hover:bg-ink-50 hover:text-ink-900"
        aria-label={`Notifications (${unreadCount})`}
      >
        {/* Bell icon */}
        <svg
          className="h-5 w-5"
          fill="none"
          stroke="currentColor"
          viewBox="0 0 24 24"
          xmlns="http://www.w3.org/2000/svg"
        >
          <path
            strokeLinecap="round"
            strokeLinejoin="round"
            strokeWidth={2}
            d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"
          />
        </svg>

        {/* Notification badge */}
        {unreadCount > 0 ? (
          <span className="absolute -top-1 -right-1 flex h-5 w-5 items-center justify-center rounded-full bg-accent-600 text-[10px] font-semibold text-white">
            {unreadCount > 9 ? '9+' : unreadCount}
          </span>
        ) : null}
      </button>

      {/* Dropdown panel */}
      {isOpen ? (
        <div className="absolute right-0 mt-2 w-80 rounded-lg border border-ink-200 bg-white shadow-lg z-50">
          <div className="border-b border-ink-100 px-4 py-3">
            <h3 className="text-sm font-semibold text-ink-900">Notifications</h3>
            <p className="text-xs text-ink-500">
              {unreadCount === 0
                ? 'No new notifications'
                : `${unreadCount} notification${unreadCount === 1 ? '' : 's'}`}
            </p>
          </div>

          <div className="max-h-96 overflow-y-auto">
            {notifications.length === 0 ? (
              <div className="px-4 py-6 text-center">
                <p className="text-sm text-ink-500">
                  No notifications yet. They appear when a return is created, inspected, or decided.
                </p>
              </div>
            ) : (
              <ul className="divide-y divide-ink-100">
                {notifications.map((notification) => (
                  <li
                    key={notification.id}
                    className="px-4 py-3 hover:bg-ink-50 transition-colors duration-150"
                  >
                    <p className="text-sm font-semibold text-ink-800">{notification.title}</p>
                    <p className="text-sm text-ink-600 mt-0.5">{notification.message}</p>
                    <p className="text-xs text-ink-400 mt-1">
                      {notification.type} · {formatDate(notification.createdAt)}
                    </p>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      ) : null}
    </div>
  )
}