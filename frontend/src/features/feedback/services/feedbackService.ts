import { FEEDBACK_API_BASE } from '../../../config/api'
import type {
  CreateFeedbackRequest,
  CustomerFeedback,
  OperationsDashboardData,
  FeedbackError,
} from '../types/feedback'

/**
 * Reads a friendly error message off a non-OK fetch Response.
 *
 * The backend normally returns a JSON body shaped like `FeedbackError`, but
 * infrastructure-level failures (a proxy timeout, an HTML error page from a
 * gateway, a plain-text 502/504) will not be valid JSON. Without this guard,
 * `response.json()` itself throws a raw `SyntaxError` ('Unexpected token <
 * in JSON') that replaces the intended friendly message and confuses users.
 * Falling back to a generic, status-code-based message keeps failures
 * user-readable regardless of what the failing layer actually returned.
 */
async function readErrorMessage(response: Response, fallback: string): Promise<string> {
  try {
    const errorData: FeedbackError = await response.json()
    return errorData.message || fallback
  } catch {
    return `${fallback} (${response.status})`
  }
}

class FeedbackService {
  async submitFeedback(request: CreateFeedbackRequest): Promise<CustomerFeedback> {
    const response = await fetch(`${FEEDBACK_API_BASE}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(request),
    })

    if (!response.ok) {
      throw new Error(await readErrorMessage(response, 'Failed to submit feedback'))
    }

    return response.json()
  }

  async getFeedbackByReturnRequest(returnRequestId: string): Promise<CustomerFeedback> {
    const response = await fetch(`${FEEDBACK_API_BASE}/return/${returnRequestId}`)

    if (!response.ok) {
      throw new Error(await readErrorMessage(response, 'Failed to fetch feedback'))
    }

    return response.json()
  }

  async getOperationsDashboard(): Promise<OperationsDashboardData> {
    const response = await fetch(`${FEEDBACK_API_BASE}/operations/dashboard`)

    if (!response.ok) {
      throw new Error(await readErrorMessage(response, 'Failed to fetch dashboard data'))
    }

    return response.json()
  }

  async getAllFeedback(): Promise<CustomerFeedback[]> {
    const response = await fetch(`${FEEDBACK_API_BASE}`)

    if (!response.ok) {
      throw new Error(await readErrorMessage(response, 'Failed to fetch feedback'))
    }

    return response.json()
  }

  async deleteFeedback(id: string): Promise<void> {
    const response = await fetch(`${FEEDBACK_API_BASE}/${id}`, {
      method: 'DELETE',
    })

    if (!response.ok) {
      throw new Error(await readErrorMessage(response, 'Failed to delete feedback'))
    }
  }
}

export const feedbackService = new FeedbackService()