import { useNavigate } from 'react-router-dom'
import { useRole } from '../hooks/useRole'
import { ROLES } from '../config/roles'
import type { RoleMeta } from '../config/roles'
import { Logo } from '../components/ui/Logo'

/**
 * Role-based demo login. There is NO real authentication: selecting a
 * role card sets it in context and routes straight to that dashboard.
 * The username/password fields are intentionally present but
 * non-functional so the screen still reads as a real login.
 */
export default function LoginPage() {
  const { setRole } = useRole()
  const navigate = useNavigate()

  const handleSelect = (role: RoleMeta) => {
    setRole(role.id)
    navigate(role.path, { replace: true })
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      {/* Brand / context panel */}
      <aside className="relative hidden flex-col justify-between border-r border-ink-200 bg-white p-12 lg:flex">
        <div className="flex items-center gap-2.5">
          <Logo variant="mark" size={32} />
          <span className="text-sm font-semibold text-ink-900">
            Returns &amp; Refunds
          </span>
        </div>

        <div className="max-w-md space-y-4">
          <Logo variant="wordmark" size={56} className="text-ink-900" />
          <p className="text-xs font-medium uppercase tracking-wider text-accent-600">
            CAP-19 · Internship Capstone
          </p>
          <h1 className="text-3xl font-semibold leading-tight tracking-tight text-ink-900">
            E-commerce Returns &amp; Refunds Platform
          </h1>
          <p className="text-sm leading-relaxed text-ink-500">
            One workspace for customers, warehouse inspectors, refund analysts
            and inventory operators to move a return from request to
            resolution.
          </p>
        </div>

        <p className="text-xs text-ink-400">
          Demo environment · no real authentication
        </p>
      </aside>

      {/* Login panel */}
      <main className="flex items-center justify-center bg-ink-50 p-6 sm:p-10">
        <div className="w-full max-w-md space-y-8">
          <header className="space-y-1.5">
            <h2 className="text-2xl font-semibold tracking-tight text-ink-900">
              Sign in
            </h2>
            <p className="text-sm text-ink-500">
              Choose a role to continue. This is a demo — no password required.
            </p>
          </header>

          {/* Non-functional credential fields (visual only) */}
          <form
            className="space-y-4"
            aria-hidden="true"
            onSubmit={(e) => e.preventDefault()}
          >
            <div className="space-y-1.5">
              <label
                htmlFor="username"
                className="block text-sm font-medium text-ink-700"
              >
                Username
              </label>
              <input
                id="username"
                type="text"
                disabled
                placeholder="you@company.com"
                className="w-full cursor-not-allowed rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm text-ink-500 placeholder:text-ink-300"
              />
            </div>
            <div className="space-y-1.5">
              <label
                htmlFor="password"
                className="block text-sm font-medium text-ink-700"
              >
                Password
              </label>
              <input
                id="password"
                type="password"
                disabled
                placeholder="••••••••••••"
                className="w-full cursor-not-allowed rounded-lg border border-ink-200 bg-white px-3 py-2.5 text-sm text-ink-500 placeholder:text-ink-300"
              />
            </div>
          </form>

          <div className="flex items-center gap-3">
            <span className="h-px flex-1 bg-ink-200" />
            <span className="text-xs font-medium uppercase tracking-wider text-ink-400">
              Continue as
            </span>
            <span className="h-px flex-1 bg-ink-200" />
          </div>

          {/* Role cards — the functional entry point */}
          <ul className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
            {ROLES.map((role) => (
              <li key={role.id}>
                <button
                  type="button"
                  onClick={() => handleSelect(role)}
                  className="group flex h-full w-full flex-col items-start gap-2 rounded-xl border border-ink-200 bg-white p-4 text-left shadow-subtle transition-all duration-200 hover:-translate-y-0.5 hover:border-accent-400 hover:shadow-card-hover focus-visible:border-accent-500"
                >
                  <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-ink-50 text-xs font-semibold text-ink-600 transition-colors duration-200 group-hover:bg-accent-50 group-hover:text-accent-700">
                    {role.initials}
                  </span>
                  <span className="text-sm font-semibold tracking-tight text-ink-900">
                    {role.title}
                  </span>
                  <span className="text-xs leading-snug text-ink-500">
                    {role.description}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      </main>
    </div>
  )
}
