import { Navigate, Outlet } from 'react-router-dom'
import { useRole } from '../../hooks/useRole'
import { Sidebar } from './Sidebar'
import { TopBar } from './TopBar'
import { MobileNav } from './MobileNav'

/**
 * Authenticated app shell: sidebar + top bar wrapping the routed page
 * via <Outlet />. Rendered for every screen except login. If no demo
 * role is selected the user is redirected back to the login screen.
 */
export function AppLayout() {
  const { role } = useRole()

  if (!role) {
    return <Navigate to="/login" replace />
  }

  return (
    <div className="flex h-screen overflow-hidden bg-ink-50">
      <Sidebar />
      <div className="flex min-w-0 flex-1 flex-col">
        <TopBar />
        <main className="flex-1 overflow-y-auto p-4 md:p-8">
          <div className="mx-auto max-w-6xl">
            <Outlet />
          </div>
        </main>
        <MobileNav />
      </div>
    </div>
  )
}
