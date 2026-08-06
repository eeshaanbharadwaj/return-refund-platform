import type { ReactNode } from 'react'

/**
 * Lightweight table primitives that share the design system's borders,
 * spacing rhythm, hover states and typographic hierarchy. Reused across
 * the inspector and analyst dashboards for consistent tables.
 */

interface TableProps {
  children: ReactNode
}

export function Table({ children }: TableProps) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse text-left text-sm">
        {children}
      </table>
    </div>
  )
}

interface TableHeadProps {
  /** Column labels rendered as a header row. */
  columns: readonly string[]
  /** When true, the last column is right-aligned (e.g. actions/amount). */
  alignLastRight?: boolean
}

export function TableHead({ columns, alignLastRight = false }: TableHeadProps) {
  const lastIndex = columns.length - 1
  return (
    <thead>
      <tr className="border-b border-ink-200">
        {columns.map((label, index) => (
          <th
            key={label}
            scope="col"
            className={`whitespace-nowrap px-4 py-2.5 text-[11px] font-semibold uppercase tracking-wide text-ink-400 ${
              alignLastRight && index === lastIndex ? 'text-right' : ''
            }`}
          >
            {label}
          </th>
        ))}
      </tr>
    </thead>
  )
}

interface TableBodyProps {
  children: ReactNode
}

export function TableBody({ children }: TableBodyProps) {
  return <tbody className="divide-y divide-ink-100">{children}</tbody>
}

interface TableRowProps {
  children: ReactNode
  /** Adds a pointer cursor + hover highlight for clickable rows. */
  onClick?: () => void
  /** Marks the row as the currently selected one. */
  selected?: boolean
}

export function TableRow({ children, onClick, selected = false }: TableRowProps) {
  const interactive = onClick
    ? 'cursor-pointer hover:bg-ink-50/70'
    : ''
  const active = selected ? 'bg-accent-50/60' : ''
  return (
    <tr
      onClick={onClick}
      className={`min-h-14 transition-colors duration-150 ${interactive} ${active}`}
    >
      {children}
    </tr>
  )
}

interface TableCellProps {
  children: ReactNode
  /** Right-align (for amounts / actions). */
  right?: boolean
  /** Emphasise the value with a stronger weight/color. */
  strong?: boolean
  /** Render monospaced (for IDs). */
  mono?: boolean
  className?: string
}

export function TableCell({
  children,
  right = false,
  strong = false,
  mono = false,
  className = '',
}: TableCellProps) {
  return (
    <td
      className={`px-4 py-3 align-middle ${right ? 'text-right' : ''} ${
        mono ? 'font-mono text-xs' : ''
      } ${
        strong
          ? 'font-semibold text-ink-900'
          : 'text-ink-600'
      } ${className}`}
    >
      {children}
    </td>
  )
}
