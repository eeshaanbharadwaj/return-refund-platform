import { lazy, Suspense } from 'react'
import { Routes, Route, Navigate } from 'react-router-dom'
import { AppLayout } from './components/layout/AppLayout'
import { LoadingState } from './components/common/StateViews'
import LoginPage from './pages/LoginPage'

// Route-level code splitting keeps the initial bundle lean; the
// Recharts-heavy operations page loads only when visited.
const CustomerPage = lazy(() => import('./pages/CustomerPage'))
const InspectorPage = lazy(() => import('./pages/InspectorPage'))
const AnalystPage = lazy(() => import('./pages/AnalystPage'))
const OperationsPage = lazy(() => import('./pages/OperationsPage'))

/**
 * Route table for CAP-19.
 *  /login                     — standalone role-based login (no shell)
 *  /customer /inspector
 *  /analyst  /operations      — wrapped in the shared authenticated shell
 * Unknown routes fall back to the login screen.
 */
function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<AppLayout />}>
        <Route
          path="/customer"
          element={
            <Suspense fallback={<LoadingState />}>
              <CustomerPage />
            </Suspense>
          }
        />
        <Route
          path="/inspector"
          element={
            <Suspense fallback={<LoadingState />}>
              <InspectorPage />
            </Suspense>
          }
        />
        <Route
          path="/analyst"
          element={
            <Suspense fallback={<LoadingState />}>
              <AnalystPage />
            </Suspense>
          }
        />
        <Route
          path="/operations"
          element={
            <Suspense fallback={<LoadingState />}>
              <OperationsPage />
            </Suspense>
          }
        />
      </Route>

      <Route path="/" element={<Navigate to="/login" replace />} />
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  )
}

export default App
