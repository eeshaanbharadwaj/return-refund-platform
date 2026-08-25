import type { Order, ReturnRequest } from '../types/returns'

/**
 * Realistic mock order history for the demo customer. No backend — this
 * stands in for a "GET /orders" response.
 */
export const MOCK_ORDERS: readonly Order[] = [
  {
    id: 'ORD-10482',
    date: '2026-07-14',
    items: [
      { id: 'ITM-1', name: 'Merino Wool Crew Sweater — Charcoal', price: 8499 },
      { id: 'ITM-2', name: 'Leather Card Holder — Tan', price: 3299 },
    ],
  },
  {
    id: 'ORD-10391',
    date: '2026-06-28',
    items: [
      { id: 'ITM-3', name: 'Trail Running Shoes — Size 10', price: 10999 },
      { id: 'ITM-4', name: 'Performance Ankle Socks (3-pack)', price: 1499 },
      { id: 'ITM-5', name: 'Hydration Bottle 750ml', price: 1899 },
    ],
  },
  {
    id: 'ORD-10233',
    date: '2026-05-19',
    items: [
      { id: 'ITM-6', name: 'Noise-Cancelling Headphones', price: 24999 },
    ],
  },
  {
    id: 'ORD-10118',
    date: '2026-04-02',
    items: [
      { id: 'ITM-7', name: 'Ceramic Pour-Over Set', price: 4599 },
      { id: 'ITM-8', name: 'Organic Coffee Beans 1kg', price: 2199 },
    ],
  },
]

/**
 * Seed of active/historical returns. Different stages so the timeline
 * highlighting is visible across the lifecycle.
 */
export const MOCK_RETURNS: readonly ReturnRequest[] = [
  {
    id: 'RET-5521',
    orderId: 'ORD-10391',
    itemId: 'ITM-3',
    itemName: 'Trail Running Shoes — Size 10',
    reason: 'wrong_size',
    requestedAt: '2026-07-20',
    stage: 'inspected',
    amount: 10999,
  },
  {
    id: 'RET-5498',
    orderId: 'ORD-10233',
    itemId: 'ITM-6',
    itemName: 'Noise-Cancelling Headphones',
    reason: 'defective',
    requestedAt: '2026-07-11',
    stage: 'refund_approved',
    amount: 24999,
  },
]
