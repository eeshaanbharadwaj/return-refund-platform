/**
 * CAP-19 — Inspector domain types. Models returns that have arrived at
 * the warehouse and await receipt/inspection, plus the condition grading
 * and disposition an inspector records. UI-free so they stay reusable.
 */

/** Where a returned item is in the inspector's queue. */
export type InspectionStatus = 'awaiting_receipt' | 'awaiting_inspection' | 'inspected'

export interface InspectionStatusOption {
  value: InspectionStatus
  label: string
}

export const INSPECTION_STATUSES: readonly InspectionStatusOption[] = [
  { value: 'awaiting_receipt', label: 'Awaiting receipt' },
  { value: 'awaiting_inspection', label: 'Awaiting inspection' },
  { value: 'inspected', label: 'Inspected' },
] as const

/** Condition grade an inspector assigns to the physical item. */
export type ItemCondition = 'good' | 'damaged' | 'missing_parts'

export interface ItemConditionOption {
  value: ItemCondition
  label: string
  description: string
}

export const ITEM_CONDITIONS: readonly ItemConditionOption[] = [
  { value: 'good', label: 'Good', description: 'Undamaged and complete.' },
  {
    value: 'damaged',
    label: 'Damaged',
    description: 'Cosmetic or functional damage.',
  },
  {
    value: 'missing_parts',
    label: 'Missing parts',
    description: 'Accessories or components missing.',
  },
] as const

/** What happens to the item after inspection. */
export type Disposition = 'resale' | 'refurbish' | 'dispose'

export interface DispositionOption {
  value: Disposition
  label: string
  description: string
}

export const DISPOSITIONS: readonly DispositionOption[] = [
  {
    value: 'resale',
    label: 'Resale',
    description: 'Return to sellable inventory.',
  },
  {
    value: 'refurbish',
    label: 'Refurbish',
    description: 'Repair before restocking.',
  },
  {
    value: 'dispose',
    label: 'Dispose',
    description: 'Write off — not recoverable.',
  },
] as const

/** A return item queued for inspection. */
export interface InspectionItem {
  id: string
  orderId: string
  itemName: string
  customerName: string
  /** ISO date the return was requested. */
  requestedAt: string
  /** Refund value at stake, in INR. */
  amount: number
  status: InspectionStatus
  /** Recorded condition once inspected. */
  condition?: ItemCondition
  /** Recorded disposition once inspected. */
  disposition?: Disposition
}

/** Payload produced by the inspection detail form. */
export interface InspectionResult {
  id: string
  status: InspectionStatus
  condition: ItemCondition
  disposition: Disposition
}

/** Helpers to resolve human labels from enum values. */
export function conditionLabel(value: ItemCondition): string {
  return ITEM_CONDITIONS.find((c) => c.value === value)?.label ?? value
}

export function dispositionLabel(value: Disposition): string {
  return DISPOSITIONS.find((d) => d.value === value)?.label ?? value
}

export function inspectionStatusLabel(value: InspectionStatus): string {
  return INSPECTION_STATUSES.find((s) => s.value === value)?.label ?? value
}
