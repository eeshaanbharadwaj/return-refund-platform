import type { PendingRefund, ReconciliationEntry } from '../types/refunds'

/**
 * Refunds awaiting analyst approval. Stands in for a
 * "GET /analyst/pending" response. Amounts are in INR.
 */
export const MOCK_PENDING_REFUNDS: readonly PendingRefund[] = [
  {
    id: 'RF-8801',
    orderId: 'ORD-10471',
    itemName: 'Trail Running Shoes — Size 10',
    customerName: 'Priya Nair',
    amount: 10999,
    outcome: 'good',
    inspectedAt: '2026-07-27',
  },
  {
    id: 'RF-8798',
    orderId: 'ORD-10465',
    itemName: 'Ceramic Pour-Over Set',
    customerName: 'Vikram Iyer',
    amount: 4599,
    outcome: 'damaged',
    inspectedAt: '2026-07-26',
  },
  {
    id: 'RF-8794',
    orderId: 'ORD-10450',
    itemName: 'Leather Card Holder — Tan',
    customerName: 'Sneha Reddy',
    amount: 3299,
    outcome: 'good',
    inspectedAt: '2026-07-25',
  },
  {
    id: 'RF-8789',
    orderId: 'ORD-10442',
    itemName: 'Hydration Bottle 750ml',
    customerName: 'Arjun Kapoor',
    amount: 1899,
    outcome: 'missing_parts',
    inspectedAt: '2026-07-24',
  },
]

/**
 * Reconciliation ledger of refund payment statuses. Stands in for a
 * "GET /analyst/reconciliation" response. Amounts are in INR.
 */
export const MOCK_RECONCILIATION: readonly ReconciliationEntry[] = [
  {
    id: 'RF-8770',
    orderId: 'ORD-10402',
    itemName: 'Noise-Cancelling Headphones',
    amount: 24999,
    status: 'paid',
    updatedAt: '2026-07-22',
  },
  {
    id: 'RF-8765',
    orderId: 'ORD-10395',
    itemName: 'Merino Wool Crew Sweater — Charcoal',
    amount: 8499,
    status: 'approved',
    updatedAt: '2026-07-21',
  },
  {
    id: 'RF-8758',
    orderId: 'ORD-10388',
    itemName: 'Performance Ankle Socks (3-pack)',
    amount: 1499,
    status: 'pending',
    updatedAt: '2026-07-20',
  },
  {
    id: 'RF-8741',
    orderId: 'ORD-10377',
    itemName: 'Organic Coffee Beans 1kg',
    amount: 2199,
    status: 'failed',
    updatedAt: '2026-07-19',
  },
  {
    id: 'RF-8736',
    orderId: 'ORD-10369',
    itemName: 'Stainless Steel Watch',
    amount: 15999,
    status: 'paid',
    updatedAt: '2026-07-18',
  },
]
