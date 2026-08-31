import { AUDIT_API_BASE } from '../../../config/api'

export interface AuditLogEntry {
  id: string
  returnRequestId: string
  action: string
  actor: string
  previousState?: string
  newState?: string
  details?: string
  timestamp: string
}

export async function fetchAuditLogs(
  returnRequestId: string,
): Promise<AuditLogEntry[]> {
  const response = await fetch(
    `${AUDIT_API_BASE}/return/${encodeURIComponent(returnRequestId)}`,
  )
  if (!response.ok) {
    throw new Error(`Failed to load audit trail (${response.status})`)
  }

  return (await response.json()) as AuditLogEntry[]
}
