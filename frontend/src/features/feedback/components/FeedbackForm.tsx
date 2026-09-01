import { useState } from 'react'
import { Card, CardHeader } from '../../../components/ui/Card'
import { Button } from '../../../components/ui/Button'
import { Modal } from '../../../components/ui/Modal'
import { feedbackService } from '../services/feedbackService'
import type { CreateFeedbackRequest } from '../types/feedback'
import type { ReturnRequest } from '../../customer/types/returns'

interface FeedbackFormProps {
  returnRequest: ReturnRequest
  onSuccess?: () => void
}

interface FeedbackModalProps {
  isOpen: boolean
  onClose: () => void
  returnRequest: ReturnRequest
  onSuccess?: () => void
}

function StarRating({ rating, onRatingChange, readonly = false }: {
  rating: number
  onRatingChange?: (rating: number) => void
  readonly?: boolean
}) {
  return (
    <div className="flex gap-1">
      {[1, 2, 3, 4, 5].map((star) => (
        <button
          key={star}
          type="button"
          disabled={readonly}
          onClick={() => onRatingChange?.(star)}
          className={`text-2xl transition-transform hover:scale-110 ${
            readonly ? 'cursor-default' : 'cursor-pointer'
          }`}
        >
          {star <= rating ? '⭐' : '☆'}
        </button>
      ))}
    </div>
  )
}

function FeedbackModal({ isOpen, onClose, returnRequest, onSuccess }: FeedbackModalProps) {
  const [rating, setRating] = useState(0)
  const [comment, setComment] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState(false)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)
    setIsSubmitting(true)

    try {
      const request: CreateFeedbackRequest = {
        returnRequestId: returnRequest.id,
        orderId: returnRequest.orderId,
        itemName: returnRequest.itemName,
        rating,
        comment: comment.trim() || undefined,
        customerEmail: `customer+${returnRequest.orderId}@capsule.local`,
      }

      await feedbackService.submitFeedback(request)
      setSuccess(true)
      onSuccess?.()
      
      // Close modal after showing success
      setTimeout(() => {
        onClose()
        setSuccess(false)
        setRating(0)
        setComment('')
      }, 2000)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to submit feedback')
    } finally {
      setIsSubmitting(false)
    }
  }

  const handleClose = () => {
    if (!isSubmitting) {
      onClose()
      setRating(0)
      setComment('')
      setError(null)
      setSuccess(false)
    }
  }

  return (
    <Modal isOpen={isOpen} onClose={handleClose}>
      <div className="w-full max-w-md">
        <h2 className="text-xl font-semibold text-ink-900 mb-4">
          Rate Your Refund Experience
        </h2>

        {success ? (
          <div className="text-center py-8">
            <div className="text-5xl mb-4">✅</div>
            <p className="text-lg font-medium text-ink-900">Thank you for your feedback!</p>
            <p className="text-sm text-ink-500 mt-2">Your review has been submitted successfully.</p>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="block text-sm font-medium text-ink-700 mb-2">
                How would you rate your refund experience?
              </label>
              <StarRating rating={rating} onRatingChange={setRating} />
              {rating > 0 && (
                <p className="text-sm text-ink-500 mt-1">
                  {rating === 1 && 'Poor'}
                  {rating === 2 && 'Fair'}
                  {rating === 3 && 'Good'}
                  {rating === 4 && 'Very Good'}
                  {rating === 5 && 'Excellent'}
                </p>
              )}
            </div>

            <div>
              <label htmlFor="comment" className="block text-sm font-medium text-ink-700 mb-2">
                Additional Comments (Optional)
              </label>
              <textarea
                id="comment"
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                rows={4}
                className="w-full px-3 py-2 border border-ink-200 rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-transparent"
                placeholder="Share your experience with us..."
              />
            </div>

            {error && (
              <div className="p-3 bg-status-negative-bg text-status-negative-text rounded-lg text-sm">
                {error}
              </div>
            )}

            <div className="flex gap-3 pt-2">
              <Button
                type="button"
                variant="secondary"
                onClick={handleClose}
                disabled={isSubmitting}
                className="flex-1"
              >
                Cancel
              </Button>
              <Button
                type="submit"
                disabled={rating === 0 || isSubmitting}
                className="flex-1"
              >
                {isSubmitting ? 'Submitting...' : 'Submit Feedback'}
              </Button>
            </div>
          </form>
        )}
      </div>
    </Modal>
  )
}

export function FeedbackForm({ returnRequest, onSuccess }: FeedbackFormProps) {
  const [isModalOpen, setIsModalOpen] = useState(false)
  const [hasSubmitted, setHasSubmitted] = useState(false)
  const [isLoading, setIsLoading] = useState(false)

  const checkExistingFeedback = async () => {
    setIsLoading(true)
    try {
      await feedbackService.getFeedbackByReturnRequest(returnRequest.id)
      setHasSubmitted(true)
    } catch (err) {
      // Feedback doesn't exist yet
      setHasSubmitted(false)
    } finally {
      setIsLoading(false)
    }
  }

  const handleOpenModal = async () => {
    await checkExistingFeedback()
    if (!hasSubmitted) {
      setIsModalOpen(true)
    }
  }

  const handleSuccess = () => {
    setHasSubmitted(true)
    onSuccess?.()
  }

  // Only show feedback option when return is fully refunded
  if (returnRequest.stage !== 'refunded') {
    return null
  }

  return (
    <>
      {hasSubmitted ? (
        <div className="flex items-center gap-2 text-sm text-ink-600 bg-ink-50 px-3 py-2 rounded-lg">
          <span className="text-lg">✅</span>
          <span>Feedback submitted - Thank you!</span>
        </div>
      ) : (
        <Button
          onClick={handleOpenModal}
          disabled={isLoading}
          variant="secondary"
          size="sm"
        >
          {isLoading ? 'Loading...' : 'Rate Your Experience'}
        </Button>
      )}

      <FeedbackModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        returnRequest={returnRequest}
        onSuccess={handleSuccess}
      />
    </>
  )
}