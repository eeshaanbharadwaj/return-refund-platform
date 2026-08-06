/**
 * Small shared formatting helpers. Framework-agnostic and pure so they
 * are trivially reusable across dashboards.
 */

/**
 * Indian Rupee formatter using the Indian numbering system
 * (lakh/crore grouping). Decimals are only shown when the amount is not
 * a whole number, e.g. 1499 -> "₹1,499", 1499.5 -> "₹1,499.50",
 * 250000 -> "₹2,50,000".
 */
const rupeeWhole = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 0,
  maximumFractionDigits: 0,
})

const rupeeDecimal = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
})

/**
 * Format a number as INR currency in the ₹1,499 style: ₹ symbol,
 * comma-separated per Indian numbering, and no decimals unless the value
 * has a fractional part.
 */
export function formatCurrency(value: number): string {
  const isWhole = Number.isInteger(value)
  return (isWhole ? rupeeWhole : rupeeDecimal).format(value)
}

const dateFormatter = new Intl.DateTimeFormat('en-US', {
  year: 'numeric',
  month: 'short',
  day: 'numeric',
})

/** Format an ISO date string, e.g. "2026-07-14" -> "Jul 14, 2026". */
export function formatDate(isoDate: string): string {
  const parsed = new Date(isoDate)
  if (Number.isNaN(parsed.getTime())) return isoDate
  return dateFormatter.format(parsed)
}
