import type { ReactNode } from 'react'

interface ModalProps {
  title: string
  description?: string
  onClose: () => void
  children: ReactNode
  /** Accessible id used to label the dialog. */
  labelledById: string
}

/**
 * Shared modal shell: dimmed backdrop, centered (bottom-sheet on mobile)
 * panel with a consistent header + close button. Reused by the return,
 * inspection and refund detail flows for a single modal style.
 */
export function Modal({
  title,
  description,
  onClose,
  children,
  labelledById,
}: ModalProps) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-ink-900/40 p-0 sm:items-center sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-labelledby={labelledById}
    >
      <div className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-t-xl border border-ink-200 bg-white shadow-card-hover sm:rounded-xl">
        {/* Header */}
        <div className="flex items-start justify-between gap-4 border-b border-ink-200 px-5 py-4">
          <div className="space-y-1">
            <h2
              id={labelledById}
              className="text-sm font-semibold tracking-tight text-ink-900"
            >
              {title}
            </h2>
            {description ? (
              <p className="text-xs leading-relaxed text-ink-500">
                {description}
              </p>
            ) : null}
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
        {children}
      </div>
    </div>
  )
}

interface OptionCardsProps<T extends string> {
  name: string
  options: readonly { value: T; label: string; description?: string }[]
  value: T | ''
  onChange: (value: T) => void
}

/**
 * Radio-style selectable option cards. Used for condition + disposition
 * choices so selections read clearly with the accent color.
 */
export function OptionCards<T extends string>({
  name,
  options,
  value,
  onChange,
}: OptionCardsProps<T>) {
  return (
    <div className="grid gap-2 sm:grid-cols-3" role="radiogroup">
      {options.map((option) => {
        const selected = value === option.value
        return (
          <button
            type="button"
            key={option.value}
            role="radio"
            aria-checked={selected}
            aria-label={option.label}
            data-name={name}
            onClick={() => onChange(option.value)}
            className={`flex flex-col items-start gap-1 rounded-lg border p-3 text-left transition-all duration-150 ${
              selected
                ? 'border-accent-400 bg-accent-50/60 ring-1 ring-accent-200'
                : 'border-ink-200 bg-white hover:border-ink-300 hover:bg-ink-50'
            }`}
          >
            <span
              className={`text-sm font-semibold ${
                selected ? 'text-accent-700' : 'text-ink-800'
              }`}
            >
              {option.label}
            </span>
            {option.description ? (
              <span className="text-xs leading-snug text-ink-500">
                {option.description}
              </span>
            ) : null}
          </button>
        )
      })}
    </div>
  )
}
