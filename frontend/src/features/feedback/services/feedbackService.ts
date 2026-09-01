import { FEEDBACK_API_BASE } from '../../../config/api'
import type {
  CreateFeedbackRequest,
  CustomerFeedback,
  OperationsDashboardData,
  FeedbackError,
} from '../types/feedback'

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
      const errorData: FeedbackError = await response.json()
      throw new Error(errorData.message || 'Failed to submit feedback')
    }

    return response.json()
  }

  async getFeedbackByReturnRequest(returnRequestId: string): Promise<CustomerFeedback> {
    const response = await fetch(`${FEEDBACK_API_BASE}/return/${returnRequestId}`)

    if (!response.ok) {
      const errorData: FeedbackError = await response.json()
      throw new Error(errorData.message || 'Failed to fetch feedback')
    }

    return response.json()
  }

  async getOperationsDashboard(): Promise<OperationsDashboardData> {
    const response = await fetch(`${FEEDBACK_API_BASE}/operations/dashboard`)

    if (!response.ok) {
      const errorData: FeedbackError = await response.json()
      throw new Error(errorData.message || 'Failed to fetch dashboard data')
    }

    return response.json()
  }

  async getAllFeedback(): Promise<CustomerFeedback[]> {
    const response = await fetch(`${FEEDBACK_API_BASE}`)

    if (!response.ok) {
      const errorData: FeedbackError = await response.json()
      throw new Error(errorData.message || 'Failed to fetch feedback')
    }

    return response.json()
  }

  async deleteFeedback(id: string): Promise<void> {
    const response = await fetch(`${FEEDBACK_API_BASE}/${id}`, {
      method: 'DELETE',
    })

    if (!response.ok) {
      const errorData: FeedbackError = await response.json()
      throw new Error(errorData.message || 'Failed to delete feedback')
    }
  }
}

export const feedbackService = new FeedbackService()