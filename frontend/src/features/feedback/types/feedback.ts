export interface CustomerFeedback {
  id: string
  returnRequestId: string
  orderId: string
  itemName: string
  rating: number
  comment?: string
  customerEmail: string
  submittedAt: string
}

export interface CreateFeedbackRequest {
  returnRequestId: string
  orderId: string
  itemName: string
  rating: number
  comment?: string
  customerEmail?: string
}

export interface OperationsDashboardData {
  averageRating: number
  totalFeedbackCount: number
  recentFeedback: CustomerFeedback[]
  ratingDistribution: Record<number, number>
  recentComments: string[]
}

export interface FeedbackError {
  timestamp: string
  status: number
  error: string
  message: string
  fieldErrors?: Record<string, string>
}