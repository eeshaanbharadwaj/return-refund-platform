import { NavLink } from 'react-router-dom'
import { ROLES } from '../../config/roles'

/**
 * Compact bottom navigation for small screens where the sidebar is
 * hidden. Mirrors the four dashboard links.
 */
export function MobileNav() {
  return (
    <nav
      className="flex shrink-0 items-stretch border-t border-ink-200 bg-white md:hidden"
      aria-label="Dashboards"
    >
      {ROLES.map((role) => (
        <NavLink
          key={role.id}
          to={role.path}
          className={({ isActive }) =>
            [
              'flex flex-1 flex-col items-center gap-1 py-2.5 text-xs font-medium transition-colors',
              isActive ? 'text-accent-700' : 'text-ink-500',
            ].join(' ')
          }
        >
          <span
            className="flex h-6 w-6 items-center justify-center rounded-md border border-ink-200 bg-ink-50 text-[10px] font-semibold"
            aria-hidden="true"
          >
            {role.initials}
          </span>
          {role.label}
        </NavLink>
      ))}
    </nav>
  )
}
