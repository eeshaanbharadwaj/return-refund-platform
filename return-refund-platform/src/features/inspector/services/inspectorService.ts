import { MOCK_INSPECTION_QUEUE } from '../data/mockData'
import type { InspectionItem } from '../types/inspection'

/**
 * Mock data-access layer for the inspector dashboard. Simulates latency
 * so loading/error states are exercisable. No real backend calls.
 */

const LATENCY_MS = 800

const wait = (ms: number) =>
  new Promise<void>((resolve) => setTimeout(resolve, ms))

/** Simulated "GET /inspector/queue". */
export async function fetchInspectionQueue(): Promise<InspectionItem[]> {
  await wait(LATENCY_MS)
  return MOCK_INSPECTION_QUEUE.map((item) => ({ ...item }))
}
