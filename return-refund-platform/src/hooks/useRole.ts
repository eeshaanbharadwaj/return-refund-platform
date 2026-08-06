import { useContext } from 'react'
import { RoleContext } from '../context/RoleContext'
import type { RoleContextValue } from '../context/RoleContext'

/**
 * Access the current demo role context. Throws if used outside the
 * RoleProvider so misuse fails loudly during development.
 */
export function useRole(): RoleContextValue {
  const ctx = useContext(RoleContext)
  if (ctx === undefined) {
    throw new Error('useRole must be used within a RoleProvider')
  }
  return ctx
}
