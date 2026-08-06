import { createContext } from 'react'
import type { RoleId } from '../config/roles'

/**
 * Shape of the demo "auth" context. There is intentionally no real
 * authentication — the current role is plain React state used to gate
 * layout + routing for demo purposes.
 */
export interface RoleContextValue {
  /** Currently selected role, or null when logged out. */
  role: RoleId | null
  /** Select a role (used by the login screen). */
  setRole: (role: RoleId) => void
  /** Clear the role (log out). */
  clearRole: () => void
}

export const RoleContext = createContext<RoleContextValue | undefined>(
  undefined,
)
