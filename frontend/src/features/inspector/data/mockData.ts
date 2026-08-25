import type { InspectionItem } from '../types/inspection'

/**
 * Realistic mock queue of returns awaiting receipt/inspection. Stands in
 * for a "GET /inspector/queue" response — no backend. Amounts are in INR.
 */
export const MOCK_INSPECTION_QUEUE: readonly InspectionItem[] = [
  {
    id: 'RET-5601',
    orderId: 'ORD-10502',
    itemName: 'Merino Wool Crew Sweater — Charcoal',
    customerName: 'Ananya Sharma',
    requestedAt: '2026-07-28',
    amount: 8499,
    status: 'awaiting_inspection',
  },
  {
    id: 'RET-5598',
    orderId: 'ORD-10488',
    itemName: 'Noise-Cancelling Headphones',
    customerName: 'Rohan Mehta',
    requestedAt: '2026-07-27',
    amount: 24999,
    status: 'awaiting_inspection',
  },
  {
    id: 'RET-5590',
    orderId: 'ORD-10471',
    itemName: 'Trail Running Shoes — Size 10',
    customerName: 'Priya Nair',
    requestedAt: '2026-07-26',
    amount: 10999,
    status: 'awaiting_receipt',
  },
  {
    id: 'RET-5585',
    orderId: 'ORD-10465',
    itemName: 'Ceramic Pour-Over Set',
    customerName: 'Vikram Iyer',
    requestedAt: '2026-07-25',
    amount: 4599,
    status: 'awaiting_receipt',
  },
  {
    id: 'RET-5572',
    orderId: 'ORD-10450',
    itemName: 'Leather Card Holder — Tan',
    customerName: 'Sneha Reddy',
    requestedAt: '2026-07-23',
    amount: 3299,
    status: 'awaiting_inspection',
  },
  {
    id: 'RET-5560',
    orderId: 'ORD-10442',
    itemName: 'Hydration Bottle 750ml',
    customerName: 'Arjun Kapoor',
    requestedAt: '2026-07-22',
    amount: 1899,
    status: 'awaiting_receipt',
  },
]
