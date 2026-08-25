import { useCallback, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import type { RoleId } from '../config/roles'
import { RoleContext } from './RoleContext'
import type { RoleContextValue } from './RoleContext'

interface RoleProviderProps {
  children: ReactNode
}

/**
 * Holds the current demo role in local React state and exposes it via
 * context. No persistence and no real auth — refreshing resets to the
 * login screen, which is the intended demo behaviour.
 */
export function RoleProvider({ children }: RoleProviderProps) {
  const [role, setRoleState] = useState<RoleId | null>(null)

  const setRole = useCallback((next: RoleId) => setRoleState(next), [])
  const clearRole = useCallback(() => setRoleState(null), [])

  const value = useMemo<RoleContextValue>(
    () => ({ role, setRole, clearRole }),
    [role, setRole, clearRole],
  )

  return <RoleContext.Provider value={value}>{children}</RoleContext.Provider>
}
