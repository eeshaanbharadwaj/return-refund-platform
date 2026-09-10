import { Card, CardHeader } from '../../../components/ui/Card'
import { EmptyState } from '../../../components/common/StateViews'
import { feedbackService } from '../services/feedbackService'
import type { OperationsDashboardData } from '../types/feedback'
import { useCallback, useEffect, useState } from 'react'

export function FeedbackDashboard() {
  const [dashboardData, setDashboardData] = useState<OperationsDashboardData | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const loadDashboardData = useCallback(async () => {
    setIsLoading(true)
    setError(null)
    try {
      const data = await feedbackService.getOperationsDashboard()
      setDashboardData(data)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load feedback data')
    } finally {
      setIsLoading(false)
    }
  }, [])

  // Deferred via queueMicrotask so the resulting setState calls happen in a
  // callback rather than synchronously during the effect body (avoids the
  // cascading-render lint/perf warning while preserving "load on mount").
  useEffect(() => {
    queueMicrotask(() => loadDashboardData())
  }, [loadDashboardData])

  if (isLoading) {
    return (
      <Card>
        <CardHeader title="Customer Feedback" description="Loading feedback data..." />
        <div className="p-5">
          <div className="animate-pulse space-y-3">
            <div className="h-4 bg-ink-100 rounded w-1/4"></div>
            <div className="h-8 bg-ink-100 rounded w-1/2"></div>
          </div>
        </div>
      </Card>
    )
  }

  if (error) {
    return (
      <Card>
        <CardHeader title="Customer Feedback" />
        <div className="p-5">
          <div className="text-sm text-status-negative-text bg-status-negative-bg p-3 rounded-lg">
            {error}
          </div>
        </div>
      </Card>
    )
  }

  if (!dashboardData || !dashboardData.totalFeedbackCount || dashboardData.totalFeedbackCount === 0) {
    return (
      <Card>
        <CardHeader
          title="Customer Feedback"
          description="View customer ratings and comments"
        />
        <div className="p-5">
          <EmptyState
            title="No feedback yet"
            message="Customer feedback will appear here once refunds are completed and customers submit their ratings."
          />
        </div>
      </Card>
    )
  }

  const renderStars = (rating: number) => {
    return '⭐'.repeat(rating) + '☆'.repeat(5 - rating)
  }

  return (
    <div className="space-y-6">
      {/* Summary Stats */}
      <div className="grid gap-4 sm:grid-cols-2">
        <Card className="p-5">
          <p className="text-xs font-medium uppercase tracking-wide text-ink-400">
            Average Rating
          </p>
          <div className="mt-3 flex items-center gap-3">
            <p className="text-4xl font-semibold tabular-nums text-ink-900">
              {dashboardData.averageRating?.toFixed(1) || '0.0'}
            </p>
            <div className="text-2xl">{renderStars(Math.round(dashboardData.averageRating || 0))}</div>
          </div>
          <p className="mt-1 text-xs text-ink-500">
            Based on {dashboardData.totalFeedbackCount || 0} reviews
          </p>
        </Card>

        <Card className="p-5">
          <p className="text-xs font-medium uppercase tracking-wide text-ink-400">
            Total Feedback
          </p>
          <p className="mt-3 text-4xl font-semibold tabular-nums text-ink-900">
            {dashboardData.totalFeedbackCount || 0}
          </p>
          <p className="mt-1 text-xs text-ink-500">
            Customer submissions
          </p>
        </Card>
      </div>

      {/* Rating Distribution */}
      {dashboardData.ratingDistribution && (
        <Card>
          <CardHeader title="Rating Distribution" />
          <div className="p-5 space-y-3">
            {[5, 4, 3, 2, 1].map((rating) => {
              const count = dashboardData.ratingDistribution[rating] || 0
              const percentage = dashboardData.totalFeedbackCount > 0
                ? (count / dashboardData.totalFeedbackCount) * 100
                : 0
            return (
              <div key={rating} className="flex items-center gap-3">
                <div className="w-20 text-sm font-medium text-ink-700">
                  {rating} stars
                </div>
                <div className="flex-1 h-4 bg-ink-100 rounded-full overflow-hidden">
                  <div
                    className="h-full bg-brand-500 transition-all duration-300"
                    style={{ width: `${percentage}%` }}
                  />
                </div>
                <div className="w-12 text-sm text-ink-500 text-right">
                  {count}
                </div>
              </div>
            )
          })}
        </div>
      </Card>
      )}

      {/* Recent Feedback */}
      {dashboardData.recentFeedback && (
        <Card>
          <CardHeader
            title="Recent Feedback"
            description="Latest customer reviews and comments"
          />
          <div className="p-5">
            {dashboardData.recentFeedback.length === 0 ? (
              <EmptyState
                title="No recent feedback"
                message="Recent customer feedback will appear here."
              />
            ) : (
              <div className="space-y-4">
                {dashboardData.recentFeedback.map((feedback) => (
                  <div
                    key={feedback.id}
                    className="border-b border-ink-100 pb-4 last:border-0 last:pb-0"
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex-1">
                        <div className="flex items-center gap-2 mb-1">
                          <span className="text-lg">{renderStars(feedback.rating)}</span>
                          <span className="text-sm font-medium text-ink-900">
                            {feedback.itemName}
                          </span>
                        </div>
                        <p className="text-xs text-ink-500 mb-2">
                          {feedback.orderId} · {new Date(feedback.submittedAt).toLocaleDateString()}
                        </p>
                        {feedback.comment && (
                          <p className="text-sm text-ink-700 bg-ink-50 p-3 rounded-lg">
                            {feedback.comment}
                          </p>
                        )}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </Card>
      )}

      {/* Recent Comments */}
      {dashboardData.recentComments && dashboardData.recentComments.length > 0 && (
        <Card>
          <CardHeader title="Recent Comments" />
          <div className="p-5 space-y-3">
            {dashboardData.recentComments.map((comment, index) => (
              <div
                key={index}
                className="bg-ink-50 p-3 rounded-lg text-sm text-ink-700"
              >
                "{comment}"
              </div>
            ))}
          </div>
        </Card>
      )}
    </div>
  )
}