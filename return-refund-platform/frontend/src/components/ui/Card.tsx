import type { HTMLAttributes, ReactNode } from 'react'

interface CardProps extends HTMLAttributes<HTMLDivElement> {
  children: ReactNode
  /** Enable a subtle lift on hover (for interactive cards). */
  hoverable?: boolean
}

/**
 * Surface primitive: white panel with a consistent large radius, subtle
 * border and soft shadow. Optionally lifts on hover for interactive use.
 */
export function Card({
  children,
  className = '',
  hoverable = false,
  ...rest
}: CardProps) {
  const hover = hoverable
    ? 'transition-shadow duration-200 hover:shadow-card-hover'
    : ''
  return (
    <div
      className={`rounded-xl border border-ink-200 bg-white shadow-card ${hover} ${className}`}
      {...rest}
    >
      {children}
    </div>
  )
}

interface CardHeaderProps {
  title: string
  description?: string
  /** Optional trailing content (e.g. a badge or action). */
  action?: ReactNode
}

/**
 * Consistent header block for a Card. Title uses a stronger weight/size
 * than the muted description to establish clear hierarchy.
 */
export function CardHeader({ title, description, action }: CardHeaderProps) {
  return (
    <div className="flex items-start justify-between gap-4 border-b border-ink-200 px-5 py-4">
      <div className="space-y-1">
        <h2 className="text-sm font-semibold tracking-tight text-ink-900">
          {title}
        </h2>
        {description ? (
          <p className="text-xs leading-relaxed text-ink-500">{description}</p>
        ) : null}
      </div>
      {action ? <div className="shrink-0">{action}</div> : null}
    </div>
  )
}
