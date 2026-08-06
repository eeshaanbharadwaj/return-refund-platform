import { NavLink } from 'react-router-dom'
import { ROLES } from '../../config/roles'
import { Logo } from '../ui/Logo'

/**
 * Persistent left navigation. Lists all four role dashboards. The
 * active route is highlighted with the accent color. Rendered on every
 * authenticated screen.
 */
export function Sidebar() {
  return (
    <aside className="hidden w-60 shrink-0 flex-col border-r border-ink-200 bg-white md:flex">
      <div className="flex h-16 items-center gap-2.5 border-b border-ink-200 px-6">
        <Logo variant="mark" size={30} />
        <div className="leading-tight">
          <p className="text-sm font-semibold tracking-tight text-ink-900">
            Returns &amp; Refunds
          </p>
          <p className="text-xs font-medium text-ink-400">CAP-19</p>
        </div>
      </div>

      <nav className="flex-1 space-y-0.5 p-3" aria-label="Dashboards">
        <p className="px-3 pb-2 pt-3 text-xs font-medium uppercase tracking-wider text-ink-400">
          Dashboards
        </p>
        {ROLES.map((role) => (
          <NavLink
            key={role.id}
            to={role.path}
            className={({ isActive }) =>
              [
                'flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition-colors duration-150',
                isActive
                  ? 'bg-accent-50 text-accent-700'
                  : 'text-ink-600 hover:bg-ink-100 hover:text-ink-900',
              ].join(' ')
            }
          >
            <span
              className="flex h-6 w-6 items-center justify-center rounded-md border border-ink-200 bg-ink-50 text-[10px] font-semibold text-ink-500"
              aria-hidden="true"
            >
              {role.initials}
            </span>
            {role.label}
          </NavLink>
        ))}
      </nav>

      <div className="border-t border-ink-200 p-4">
        <p className="text-xs text-ink-400">Internship Capstone · Demo</p>
      </div>
    </aside>
  )
}
