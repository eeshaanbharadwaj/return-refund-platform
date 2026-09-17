import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { AppLayout } from '../components/layout/AppLayout'
import { RoleProvider } from '../context/RoleProvider'

describe('protected dashboard routes', () => {
  it('redirects to login when no demo role is selected', () => {
    render(
      <RoleProvider>
        <MemoryRouter initialEntries={['/customer']}>
          <Routes>
            <Route element={<AppLayout />}>
              <Route path="/customer" element={<div>customer dashboard</div>} />
            </Route>
            <Route path="/login" element={<div>login screen</div>} />
          </Routes>
        </MemoryRouter>
      </RoleProvider>,
    )

    expect(screen.getByText('login screen')).toBeInTheDocument()
    expect(screen.queryByText('customer dashboard')).not.toBeInTheDocument()
  })
})
