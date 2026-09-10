import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { feedbackService } from '../features/feedback/services/feedbackService'

/**
 * Exception-handling regression test (docs/ExceptionHandling.md Step 1):
 * verifies that a non-JSON error response (e.g. an HTML/plain-text 502 from
 * a proxy, or any body that fails to parse as JSON) produces a friendly,
 * status-code-based Error message instead of letting the raw
 * `SyntaxError: Unexpected token < in JSON` from `response.json()` escape
 * to the caller. The happy-path (valid JSON error body) case is also
 * covered to confirm existing behavior is unchanged.
 */
describe('feedbackService error handling', () => {
  const originalFetch = globalThis.fetch

  beforeEach(() => {
    globalThis.fetch = vi.fn()
  })

  afterEach(() => {
    globalThis.fetch = originalFetch
    vi.restoreAllMocks()
  })

  it('surfaces the backend-provided message when the error body is valid JSON', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 400,
      json: () => Promise.resolve({ message: 'Rating must be between 1 and 5' }),
    } as unknown as Response)

    await expect(
      feedbackService.submitFeedback({
        returnRequestId: 'RET-1',
        orderId: 'ORD-1',
        itemName: 'Item',
        rating: 6,
      }),
    ).rejects.toThrow('Rating must be between 1 and 5')
  })

  it('falls back to a generic, status-coded message when the error body is not valid JSON', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 502,
      json: () => Promise.reject(new SyntaxError('Unexpected token < in JSON at position 0')),
    } as unknown as Response)

    await expect(
      feedbackService.submitFeedback({
        returnRequestId: 'RET-1',
        orderId: 'ORD-1',
        itemName: 'Item',
        rating: 5,
      }),
    ).rejects.toThrow('Failed to submit feedback (502)')
  })
})
