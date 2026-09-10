import { describe, it, expect, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ReturnRequestForm } from '../features/customer/components/ReturnRequestForm'
import type { Order } from '../features/customer/types/returns'

/**
 * Second frontend smoke test suite (docs/Testing.md §6.15 TC-071/TC-072).
 * Covers the customer return-request submission form: the submit button
 * must stay disabled until order + item + reason are all selected
 * (positive/negative form-validation gating), and a successful selection
 * flow must call onSubmit with the correct payload shape.
 */
describe('ReturnRequestForm', () => {
  const mockOrders: Order[] = [
    {
      id: 'ORD-1001',
      date: '2026-09-01',
      items: [{ id: 'ITEM-1', name: 'Wireless Headphones', price: 59.99 }],
    },
  ]

  it('disables the submit button until order, item and reason are all selected', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()

    render(
      <ReturnRequestForm
        orders={mockOrders}
        preselect={null}
        submitting={false}
        error={null}
        onSubmit={onSubmit}
        onClose={vi.fn()}
      />,
    )

    const submitButton = screen.getByRole('button', { name: /submit return/i })
    expect(submitButton).toBeDisabled()

    await user.selectOptions(screen.getByLabelText(/order/i), 'ORD-1001')
    expect(submitButton).toBeDisabled() // item + reason still missing

    await user.selectOptions(screen.getByLabelText(/item/i), 'ITEM-1')
    expect(submitButton).toBeDisabled() // reason still missing

    await user.selectOptions(screen.getByLabelText(/reason/i), 'defective')
    expect(submitButton).toBeEnabled()
  })

  it('calls onSubmit with the resolved order/item/reason once the form is valid', async () => {
    const user = userEvent.setup()
    const onSubmit = vi.fn()

    render(
      <ReturnRequestForm
        orders={mockOrders}
        preselect={null}
        submitting={false}
        error={null}
        onSubmit={onSubmit}
        onClose={vi.fn()}
      />,
    )

    await user.selectOptions(screen.getByLabelText(/order/i), 'ORD-1001')
    await user.selectOptions(screen.getByLabelText(/item/i), 'ITEM-1')
    await user.selectOptions(screen.getByLabelText(/reason/i), 'defective')
    await user.click(screen.getByRole('button', { name: /submit return/i }))

    expect(onSubmit).toHaveBeenCalledWith({
      order: mockOrders[0],
      item: mockOrders[0].items[0],
      reason: 'defective',
      simulateFailure: false,
    })
  })

  it('renders the inline error alert when a previous submission failed', () => {
    render(
      <ReturnRequestForm
        orders={mockOrders}
        preselect={null}
        submitting={false}
        error="Something went wrong. Please try again."
        onSubmit={vi.fn()}
        onClose={vi.fn()}
      />,
    )

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Something went wrong. Please try again.',
    )
  })

  it('resets the selected item when the order selection changes', async () => {
    const user = userEvent.setup()
    const twoOrders: Order[] = [
      ...mockOrders,
      {
        id: 'ORD-1002',
        date: '2026-09-02',
        items: [{ id: 'ITEM-2', name: 'Running Shoes', price: 89.0 }],
      },
    ]

    render(
      <ReturnRequestForm
        orders={twoOrders}
        preselect={null}
        submitting={false}
        error={null}
        onSubmit={vi.fn()}
        onClose={vi.fn()}
      />,
    )

    await user.selectOptions(screen.getByLabelText(/order/i), 'ORD-1001')
    await user.selectOptions(screen.getByLabelText(/item/i), 'ITEM-1')

    // Switching orders should reset the item selection back to the
    // "Choose an order first"/placeholder state, disabling submit again.
    await user.selectOptions(screen.getByLabelText(/order/i), 'ORD-1002')

    const submitButton = screen.getByRole('button', { name: /submit return/i })
    expect(submitButton).toBeDisabled()
  })
})
