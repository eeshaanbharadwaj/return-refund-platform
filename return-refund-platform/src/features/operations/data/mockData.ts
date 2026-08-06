import type { OperationsAnalytics } from '../types/operations'

/**
 * Aggregated mock analytics for the operations dashboard. Stands in for
 * a "GET /operations/analytics" response. All monetary values in INR.
 */
export const MOCK_OPERATIONS_ANALYTICS: OperationsAnalytics = {
  kpis: [
    {
      id: 'total_returns',
      label: 'Total returns',
      value: '182',
      caption: 'This month',
      delta: '+8%',
      trend: 'up',
    },
    {
      id: 'avg_processing',
      label: 'Avg. processing time',
      value: '2.4 days',
      caption: 'Request to refund',
      delta: '-6%',
      trend: 'down',
    },
    {
      id: 'recovery_value',
      label: 'Recovery value',
      value: '₹8,64,200',
      caption: 'Resale + refurbish',
      delta: '+12%',
      trend: 'up',
    },
    {
      id: 'refund_success',
      label: 'Refund success rate',
      value: '94%',
      caption: 'Paid vs. failed',
      delta: '+2%',
      trend: 'up',
    },
  ],
  ageing: [
    { bucket: '0–2 days', count: 96 },
    { bucket: '3–5 days', count: 58 },
    { bucket: '6+ days', count: 28 },
  ],
  refundStatus: [
    { status: 'Pending', count: 24 },
    { status: 'Approved', count: 41 },
    { status: 'Paid', count: 108 },
    { status: 'Failed', count: 9 },
  ],
  recovery: [
    { disposition: 'Resale', value: 612000 },
    { disposition: 'Refurbish', value: 252200 },
    { disposition: 'Dispose', value: 0 },
  ],
}
