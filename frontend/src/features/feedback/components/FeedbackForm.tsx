import { useState, useEffect, useCallback, useRef } from 'react'
import { Button } from '../../../components/ui/Button'
import { Modal } from '../../../components/ui/Modal'
import { feedbackService } from '../services/feedbackService'
import type { CreateFeedbackRequest } from '../types/feedback'
import type { ReturnRequest } from '../../customer/types/returns'

interface FeedbackFormProps {
  returnRequest: ReturnRequest
  onSuccess?: () => void
}

const MAX_COMMENT_LENGTH = 500

/**
 * StarRating: Interactive star rating component with accessibility support.
 * Prevents unnecessary re-renders using memoization callbacks.
 */
function StarRating({
  rating,
  onRatingChange,
  readonly = false,
}: {
  rating: number
  onRatingChange?: (rating: number) => void
  readonly?: boolean
}) {
  const handleStarClick = useCallback(
    (star: number) => {
      if (!readonly) {
        onRatingChange?.(star)
      }
    },
    [readonly, onRatingChange]
  )

  const ratings = ['Poor', 'Fair', 'Good', 'Very Good', 'Excellent']

  return (
    <div className="flex gap-2">
      {[1, 2, 3, 4, 5].map((star) => (
        <button
          key={star}
          type="button"
          disabled={readonly}
          onClick={() => handleStarClick(star)}
          aria-label={`Rate ${star} star${star > 1 ? 's' : ''} - ${ratings[star - 1]}`}
          className={`text-3xl transition-all duration-150 ${
            readonly ? 'cursor-default' : 'cursor-pointer hover:scale-125'
          } ${star <= rating ? 'opacity-100' : 'opacity-40'}`}
        >
          {star <= rating ? '⭐' : '☆'}
        </button>
      ))}
    </div>
  )
}

/**
 * FeedbackModal: Professional feedback collection modal with full error handling,
 * validation, and smooth animations. Uses proper Modal API integration.
 *
 * Root Cause Fix (Close Button Issue):
 * - The previous implementation used an incorrect Modal API (isOpen prop doesn't exist)
 * - Now uses proper Modal component with title, labelledById, and onClose
 * - Modal's built-in close button (X) now works correctly
 * - All state is properly reset when closing to prevent stale data
 * - Added useRef to track if close is intentional vs. after success
 */
function FeedbackModal({
  isOpen,
  onClose,
  returnRequest,
  onSuccess,
}: {
  isOpen: boolean
  onClose: () => void
  returnRequest: ReturnRequest
  onSuccess?: () => void
}) {
  const [rating, setRating] = useState(0)
  const [comment, setComment] = useState('')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState(false)
  const successTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  // Validate form before submission
  const isFormValid = rating > 0

  // Reset form state when modal closes
  const resetForm = useCallback(() => {
    setRating(0)
    setComment('')
    setError(null)
    setSuccess(false)
    if (successTimerRef.current) {
      clearTimeout(successTimerRef.current)
    }
  }, [])

  // Handle modal close - either user clicked X or Cancel
  const handleClose = useCallback(() => {
    if (!isSubmitting) {
      resetForm()
      onClose()
    }
  }, [isSubmitting, resetForm, onClose])

  // Handle form submission with proper error handling
  const handleSubmit = useCallback(
    async (e: React.FormEvent) => {
      e.preventDefault()
      setError(null)

      // Validate before submission
      if (!isFormValid) {
        setError('Please select a rating before submitting')
        return
      }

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

        // Submit feedback to API
        await feedbackService.submitFeedback(request)
        setSuccess(true)
        onSuccess?.()

        // Auto-close modal after success delay
        successTimerRef.current = setTimeout(() => {
          resetForm()
          onClose()
        }, 2000)
      } catch (err) {
        const errorMessage =
          err instanceof Error
            ? err.message
            : 'Failed to submit feedback. Please try again.'
        setError(errorMessage)
      } finally {
        setIsSubmitting(false)
      }
    },
    [isFormValid, returnRequest, rating, comment, onSuccess, onClose, resetForm]
  )

  // Cleanup timer on unmount
  useEffect(() => {
    return () => {
      if (successTimerRef.current) {
        clearTimeout(successTimerRef.current)
      }
    }
  }, [])

  if (!isOpen) {
    return null
  }

  return (
    <Modal
      title="Rate Your Refund Experience"
      description="Help us improve by sharing your feedback"
      onClose={handleClose}
      labelledById="feedback-modal-title"
    >
      <div className="animate-fade-in px-5 py-6 sm:px-6">
        {success ? (
          <div className="animate-scale-in space-y-4 text-center py-8">
            <div className="text-6xl">✅</div>
            <div className="space-y-2">
              <p className="text-lg font-semibold text-ink-900">
                Thank you for your feedback!
              </p>
              <p className="text-sm text-ink-500">
                Your review has been submitted successfully. Closing now...
              </p>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-5">
            {/* Star Rating Section */}
            <div className="space-y-3">
              <div>
                <label className="block text-sm font-semibold text-ink-900 mb-1">
                  How would you rate your refund experience? *
                </label>
                <p className="text-xs text-ink-500 mb-3">
                  Your honest feedback helps us serve you better
                </p>
              </div>

              <StarRating rating={rating} onRatingChange={setRating} />

              {rating > 0 && (
                <p className="text-sm font-medium text-brand-600">
                  {rating === 1 && '😞 Poor - We can do better'}
                  {rating === 2 && '😕 Fair - Room for improvement'}
                  {rating === 3 && '😊 Good - Satisfied'}
                  {rating === 4 && '😄 Very Good - Impressed'}
                  {rating === 5 && '🤩 Excellent - Highly satisfied'}
                </p>
              )}
            </div>

            {/* Comment Section */}
            <div className="space-y-2">
              <label htmlFor="feedback-comment" className="block text-sm font-medium text-ink-700">
                Additional Comments
              </label>
              <textarea
                id="feedback-comment"
                value={comment}
                onChange={(e) => setComment(e.target.value.slice(0, MAX_COMMENT_LENGTH))}
                maxLength={MAX_COMMENT_LENGTH}
                rows={4}
                placeholder="Share your experience with us (optional)..."
                className="w-full px-4 py-3 border border-ink-200 rounded-lg text-sm transition-all duration-200 focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-transparent resize-none"
                disabled={isSubmitting}
              />
              <div className="flex justify-between items-center">
                <p className="text-xs text-ink-500">Optional</p>
                <p className="text-xs font-medium text-ink-400">
                  {comment.length}/{MAX_COMMENT_LENGTH}
                </p>
              </div>
            </div>

            {/* Error Message */}
            {error && (
              <div className="animate-fade-in p-3 bg-red-50 border border-red-200 rounded-lg">
                <p className="text-sm font-medium text-red-700 flex items-start gap-2">
                  <span className="text-lg">⚠️</span>
                  <span>{error}</span>
                </p>
              </div>
            )}

            {/* Validation Message */}
            {!isFormValid && (
              <p className="text-xs text-ink-500 italic">
                ✓ Please select a star rating before submitting
              </p>
            )}

            {/* Action Buttons */}
            <div className="flex gap-3 pt-4 border-t border-ink-100">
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
                disabled={!isFormValid || isSubmitting}
                className="flex-1"
              >
                {isSubmitting ? (
                  <span className="flex items-center justify-center gap-2">
                    <span className="animate-spin">⏳</span>
                    Submitting...
                  </span>
                ) : (
                  'Submit Feedback'
                )}
              </Button>
            </div>

            {/* Additional Help Text */}
            <p className="text-xs text-ink-400 text-center mt-2">
              Your feedback helps us improve our service
            </p>
          </form>
        )}
      </div>

      {/* Add smooth animations via styles */}
      <style>{`
        @keyframes fadeIn {
          from {
            opacity: 0;
          }
          to {
            opacity: 1;
          }
        }
        @keyframes scaleIn {
          from {
            opacity: 0;
            transform: scale(0.95);
          }
          to {
            opacity: 1;
            transform: scale(1);
          }
        }
        .animate-fade-in {
          animation: fadeIn 0.3s ease-in-out;
        }
        .animate-scale-in {
          animation: scaleIn 0.4s ease-out;
        }
      `}</style>
    </Modal>
  )
}

/**
 * FeedbackForm: Main feedback form component that manages modal state
 * and checks for existing feedback submissions.
 *
 * Features:
 * - Checks if customer has already submitted feedback on mount
 * - Shows "Already submitted" state if feedback exists
 * - Opens modal only if no feedback exists
 * - Handles loading states properly
 * - Memoizes callbacks to prevent unnecessary re-renders
 */
export function FeedbackForm({ returnRequest, onSuccess }: FeedbackFormProps) {
  const [isModalOpen, setIsModalOpen] = useState(false)
  const [hasSubmitted, setHasSubmitted] = useState(false)
  const [isChecking, setIsChecking] = useState(true)

  // Check for existing feedback on mount and when return ID changes
  useEffect(() => {
    let isMounted = true // Prevent state updates on unmounted component

    const checkExistingFeedback = async () => {
      // Only check if return is in refunded stage
      if (returnRequest.stage !== 'refunded') {
        if (isMounted) {
          setIsChecking(false)
        }
        return
      }

      setIsChecking(true)
      try {
        // Try to fetch existing feedback
        await feedbackService.getFeedbackByReturnRequest(returnRequest.id)
        // If we get here, feedback exists
        if (isMounted) {
          setHasSubmitted(true)
        }
      } catch (err) {
        // NOTE: this catch is reached both for the expected "no feedback
        // submitted yet" case (backend 404) AND for any other failure
        // (network error, 500, malformed response) - feedbackService does
        // not currently expose the HTTP status to distinguish them. We
        // deliberately keep the existing behavior (treat any failure as
        // "not yet submitted" so the form stays usable) rather than
        // blocking the customer, but we log unexpected failures so a real
        // backend outage is still visible during troubleshooting.
        console.warn('Could not confirm existing feedback status:', err)
        if (isMounted) {
          setHasSubmitted(false)
        }
      } finally {
        if (isMounted) {
          setIsChecking(false)
        }
      }
    }

    checkExistingFeedback()

    return () => {
      isMounted = false
    }
  }, [returnRequest.id, returnRequest.stage])

  // Handle successful feedback submission
  const handleSuccess = useCallback(() => {
    setHasSubmitted(true)
    onSuccess?.()
  }, [onSuccess])

  // Handle opening modal
  const handleOpenModal = useCallback(() => {
    if (!hasSubmitted && !isChecking) {
      setIsModalOpen(true)
    }
  }, [hasSubmitted, isChecking])

  // Handle closing modal
  const handleCloseModal = useCallback(() => {
    setIsModalOpen(false)
  }, [])

  // Only show feedback option when return is fully refunded
  if (returnRequest.stage !== 'refunded') {
    return null
  }

  return (
    <>
      {hasSubmitted ? (
        // Success state: show confirmation message
        <div className="flex items-center gap-2 text-sm font-medium text-emerald-700 bg-emerald-50 px-4 py-3 rounded-lg border border-emerald-200 animate-fade-in">
          <span className="text-lg" aria-hidden="true">
            ✅
          </span>
          <span>Feedback submitted - Thank you for your review!</span>
        </div>
      ) : (
        // Initial state: show button to open feedback form
        <Button
          onClick={handleOpenModal}
          disabled={isChecking}
          variant="secondary"
          size="sm"
          className="transition-all duration-200"
        >
          {isChecking ? (
            <span className="flex items-center gap-2">
              <span className="animate-spin">⏳</span>
              Checking...
            </span>
          ) : (
            '⭐ Rate Your Experience'
          )}
        </Button>
      )}

      {/* Feedback Modal - only renders when open to avoid DOM bloat */}
      <FeedbackModal
        isOpen={isModalOpen}
        onClose={handleCloseModal}
        returnRequest={returnRequest}
        onSuccess={handleSuccess}
      />

      {/* Inline animations */}
      <style>{`
        @keyframes fadeIn {
          from {
            opacity: 0;
            transform: translateY(-4px);
          }
          to {
            opacity: 1;
            transform: translateY(0);
          }
        }
        .animate-fade-in {
          animation: fadeIn 0.3s ease-out;
        }
      `}</style>
    </>
  )
}