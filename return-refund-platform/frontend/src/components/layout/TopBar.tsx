import { useNavigate } from 'react-router-dom'
import { useRole } from '../../hooks/useRole'
import { ROLE_BY_ID } from '../../config/roles'

/**
 * Top bar shown on every authenticated screen. Surfaces the current
 * role and a Switch role action that clears the demo session and
 * returns to login.
 */
export function TopBar() {
  const { role, clearRole } = useRole()
  const navigate = useNavigate()

  const current = role ? ROLE_BY_ID[role] : null

  const handleSwitch = () => {
    clearRole()
    navigate('/login', { replace: true })
  }

  return (
    <header className="flex h-16 shrink-0 items-center justify-between border-b border-ink-200 bg-white px-4 md:px-6">
      <div className="min-w-0">
        <p className="truncate text-sm font-semibold text-ink-900">
          {current?.title ?? 'Dashboard'}
        </p>
        <p className="text-xs text-ink-400">E-commerce Returns &amp; Refunds</p>
      </div>

      <div className="flex items-center gap-3">
        <div className="flex items-center gap-2.5 rounded-lg border border-ink-200 bg-ink-50 px-3 py-1.5">
          <span className="flex h-6 w-6 items-center justify-center rounded-md bg-accent-600 text-[10px] font-semibold text-white">
            {current?.initials ?? '—'}
          </span>
          <div className="leading-tight">
            <p className="text-[10px] font-medium uppercase tracking-wide text-ink-400">
              Signed in as
            </p>
            <p className="text-sm font-semibold text-ink-800">
              {current?.title ?? 'Guest'}
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={handleSwitch}
          className="rounded-lg border border-ink-200 bg-white px-3 py-2 text-sm font-medium text-ink-600 transition-colors duration-150 hover:border-ink-300 hover:bg-ink-50 hover:text-ink-900"
        >
          Switch role
        </button>
      </div>
    </header>
  )
}
