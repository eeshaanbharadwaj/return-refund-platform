/**
 * CAP-19 — Operations domain types. Aggregated analytics for the
 * inventory operator dashboard: KPIs, return ageing, refund-status
 * breakdown and recovery value by disposition. UI-free.
 */

/** A headline metric shown in a KPI card. */
export interface Kpi {
  id: string
  label: string
  /** Preformatted display value (e.g. "₹3,24,500", "2.4 days", "92%"). */
  value: string
  /** Short supporting caption. */
  caption: string
  /** Optional period-over-period delta, e.g. "+8%" or "-3%". */
  delta?: string
  /** Direction of the delta for coloring. */
  trend?: 'up' | 'down'
}

/** A bucket in the return-ageing distribution. */
export interface AgeingBucket {
  /** Bucket label, e.g. "0–2 days". */
  bucket: string
  /** Number of returns in the bucket. */
  count: number
}

/** A slice of the refund-status breakdown. */
export interface RefundStatusSlice {
  status: 'Pending' | 'Approved' | 'Paid' | 'Failed'
  count: number
}

/** Recovery value attributed to a disposition type (in INR). */
export interface RecoveryByDisposition {
  disposition: 'Resale' | 'Refurbish' | 'Dispose'
  /** Recovered value in INR. */
  value: number
}

export interface OperationsAlert {
  id: string
  severity: 'critical' | 'warning'
  title: string
  message: string
  slaTarget: string
}

/** The full operations analytics payload. */
export interface OperationsAnalytics {
  kpis: Kpi[]
  ageing: AgeingBucket[]
  refundStatus: RefundStatusSlice[]
  recovery: RecoveryByDisposition[]
  alerts?: OperationsAlert[]
}
