import { describe, it, expect } from 'vitest'
import { renderHook, act } from '@testing-library/react'
import type { ReactNode } from 'react'
import { RoleProvider } from '../context/RoleProvider'
import { useRole } from '../hooks/useRole'

/**
 * First frontend smoke test suite (introduced as part of docs/Testing.md
 * §5 P3 item: "Introduce a frontend test framework"). Covers the role-gating
 * mechanism that the entire dashboard routing relies on (see
 * RoleContext.ts: "There is intentionally no real authentication").
 */
describe('useRole', () => {
  function wrapper({ children }: { children: ReactNode }) {
    return <RoleProvider>{children}</RoleProvider>
  }

  it('throws when used outside of a RoleProvider', () => {
    // Verifies the documented "fail loudly during development" contract.
    expect(() => renderHook(() => useRole())).toThrow(
      'useRole must be used within a RoleProvider',
    )
  })

  it('starts with role=null (logged out) by default', () => {
    const { result } = renderHook(() => useRole(), { wrapper })
    expect(result.current.role).toBeNull()
  })

  it('setRole updates the current role', () => {
    const { result } = renderHook(() => useRole(), { wrapper })

    act(() => {
      result.current.setRole('customer')
    })

    expect(result.current.role).toBe('customer')
  })

  it('clearRole resets the role back to null (logout)', () => {
    const { result } = renderHook(() => useRole(), { wrapper })

    act(() => {
      result.current.setRole('analyst')
    })
    expect(result.current.role).toBe('analyst')

    act(() => {
      result.current.clearRole()
    })
    expect(result.current.role).toBeNull()
  })

  it('supports switching between all four documented roles', () => {
    const { result } = renderHook(() => useRole(), { wrapper })

    const roles: Array<'customer' | 'inspector' | 'analyst' | 'operations'> = [
      'customer',
      'inspector',
      'analyst',
      'operations',
    ]

    for (const role of roles) {
      act(() => {
        result.current.setRole(role)
      })
      expect(result.current.role).toBe(role)
    }
  })
})
