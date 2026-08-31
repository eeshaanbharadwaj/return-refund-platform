import { Card, CardHeader } from '../../../components/ui/Card'
import type { OperationsAlert } from '../types/operations'

interface AlertsPanelProps {
  alerts: OperationsAlert[]
}

const SEVERITY_STYLES: Record<string, { bg: string; border: string; icon: string; label: string }> = {
  critical: {
    bg: 'bg-red-50',
    border: 'border-red-200',
    icon: '🔴',
    label: 'Critical',
  },
  warning: {
    bg: 'bg-amber-50',
    border: 'border-amber-200',
    icon: '🟡',
    label: 'Warning',
  },
}

/**
 * Renders operational SLA alerts from the analytics backend.
 * Critical alerts appear first. Each shows severity, title,
 * actionable message, and SLA target reference.
 */
export function AlertsPanel({ alerts }: AlertsPanelProps) {
  if (alerts.length === 0) {
    return (
      <Card>
        <CardHeader
          title="Operational Alerts"
          description="No active SLA warnings or health alerts."
        />
        <div className="px-5 pb-5">
          <div className="flex items-center gap-2 rounded-lg bg-green-50 border border-green-200 px-4 py-3">
            <span>✅</span>
            <p className="text-sm font-medium text-green-800">
              All systems nominal — no SLA breaches detected.
            </p>
          </div>
        </div>
      </Card>
    )
  }

  const sorted = [...alerts].sort((a, b) =>
    a.severity === 'critical' && b.severity !== 'critical' ? -1 : 1,
  )

  return (
    <Card>
      <CardHeader
        title="Operational Alerts"
        description={`${alerts.length} active alert(s) requiring attention.`}
      />
      <ul className="divide-y divide-ink-100 px-5 pb-5">
        {sorted.map((alert) => {
          const style = SEVERITY_STYLES[alert.severity] ?? SEVERITY_STYLES.warning
          return (
            <li
              key={alert.id}
              className={`flex gap-3 rounded-lg ${style.bg} border ${style.border} px-4 py-3 mb-2 last:mb-0`}
            >
              <span className="mt-0.5 text-base">{style.icon}</span>
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2">
                  <span className="text-xs font-semibold uppercase tracking-wide text-ink-500">
                    {style.label}
                  </span>
                  <span className="text-xs text-ink-400">·</span>
                  <span className="text-xs text-ink-400">{alert.slaTarget}</span>
                </div>
                <p className="mt-0.5 text-sm font-semibold text-ink-800">
                  {alert.title}
                </p>
                <p className="mt-0.5 text-sm text-ink-600">{alert.message}</p>
              </div>
            </li>
          )
        })}
      </ul>
    </Card>
  )
}
