interface PlaceholderPageProps {
  /** Page heading (role dashboard title). */
  title: string
  /** Short supporting description of the persona's scope. */
  description: string
}

/**
 * Lightweight placeholder for dashboard screens that will be built in a
 * later step. Renders a heading, description and an empty-state panel so
 * the shell reads as a real product while the pages are stubbed.
 */
export function PlaceholderPage({ title, description }: PlaceholderPageProps) {
  return (
    <section className="space-y-6">
      <header className="space-y-1">
        <h1 className="text-2xl font-semibold tracking-tight text-ink-900">
          {title}
        </h1>
        <p className="text-sm text-ink-500">{description}</p>
      </header>

      <div className="flex min-h-64 flex-col items-center justify-center rounded-xl border border-dashed border-ink-300 bg-white p-10 text-center">
        <span className="mb-3 flex h-10 w-10 items-center justify-center rounded-lg border border-ink-200 bg-ink-50 text-ink-400">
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
            <rect x="3" y="3" width="18" height="18" rx="2" />
            <path d="M3 9h18M9 21V9" />
          </svg>
        </span>
        <p className="text-sm font-semibold text-ink-800">Coming soon</p>
        <p className="mt-1 max-w-sm text-sm text-ink-500">
          This dashboard will be built in a later step. Routing, layout and
          role switching are wired up and ready.
        </p>
      </div>
    </section>
  )
}
