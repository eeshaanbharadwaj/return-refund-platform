import { RETURN_STAGE_META, RETURN_STAGES } from '../types/returns'
import type { ReturnStage } from '../types/returns'

interface StatusTimelineProps {
  /** The stage the return is currently at. */
  current: ReturnStage
}

type StepState = 'complete' | 'current' | 'upcoming'

function getStepState(index: number, currentIndex: number): StepState {
  if (index < currentIndex) return 'complete'
  if (index === currentIndex) return 'current'
  return 'upcoming'
}

const NODE_CLASSES: Record<StepState, string> = {
  complete: 'border-accent-600 bg-accent-600 text-white',
  current: 'border-accent-600 bg-white text-accent-700 ring-4 ring-accent-100',
  upcoming: 'border-ink-200 bg-white text-ink-300',
}

const LABEL_CLASSES: Record<StepState, string> = {
  complete: 'text-ink-700',
  current: 'text-ink-900 font-semibold',
  upcoming: 'text-ink-400',
}

/**
 * Horizontal (desktop) / vertical (mobile) lifecycle timeline for a
 * single return. Completed stages are filled with the accent color, the
 * current stage is ringed, upcoming stages are muted.
 */
export function StatusTimeline({ current }: StatusTimelineProps) {
  const currentIndex = RETURN_STAGES.indexOf(current)

  return (
    <ol className="flex flex-col gap-0 sm:flex-row sm:gap-2">
      {RETURN_STAGE_META.map((stage, index) => {
        const state = getStepState(index, currentIndex)
        const isLast = index === RETURN_STAGE_META.length - 1

        return (
          <li
            key={stage.id}
            className="flex flex-1 gap-3 sm:flex-col sm:gap-2"
            aria-current={state === 'current' ? 'step' : undefined}
          >
            {/* Node + connector */}
            <div className="flex flex-col items-center sm:flex-row sm:items-center sm:gap-2">
              <span
                className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-full border text-xs font-semibold ${NODE_CLASSES[state]}`}
              >
                {state === 'complete' ? (
                  <svg
                    width="14"
                    height="14"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="3"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    aria-hidden="true"
                  >
                    <path d="M20 6 9 17l-5-5" />
                  </svg>
                ) : (
                  index + 1
                )}
              </span>
              {!isLast ? (
                <span
                  className={`my-1 h-6 w-px sm:my-0 sm:h-px sm:w-full sm:flex-1 ${
                    state === 'complete' ? 'bg-accent-600' : 'bg-ink-200'
                  }`}
                  aria-hidden="true"
                />
              ) : null}
            </div>

            {/* Label */}
            <div className="pb-4 sm:pb-0">
              <p className={`text-sm ${LABEL_CLASSES[state]}`}>{stage.label}</p>
              <p className="mt-0.5 text-xs text-ink-400">{stage.description}</p>
            </div>
          </li>
        )
      })}
    </ol>
  )
}
