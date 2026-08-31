import { useState, useEffect } from 'react'
import { Card, CardHeader } from '../../../components/ui/Card'
import { Button } from '../../../components/ui/Button'
import { AuditTrail } from '../../customer/components/AuditTrail'
import { fetchAuditLogs, type AuditLogEntry } from '../../customer/services/auditService'

interface AuditTrailsSectionProps {
  /** Optional initial return request ID to load */
  initialReturnId?: string
  /** Section title */
  title?: string
  /** Section description */
  description?: string
}

/**
 * Dedicated Audit Trails section for staff dashboards.
 * Allows viewing audit logs for specific return requests.
 */
export function AuditTrailsSection({ 
  initialReturnId, 
  title = "Audit Trails",
  description = "View detailed audit logs for return requests."
}: AuditTrailsSectionProps) {
  const [searchId, setSearchId] = useState(initialReturnId ?? '')
  const [auditEntries, setAuditEntries] = useState<AuditLogEntry[]>([])
  const [auditLoading, setAuditLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const handleSearch = () => {
    if (!searchId.trim()) return
    
    setAuditLoading(true)
    setError(null)
    
    void fetchAuditLogs(searchId.trim())
      .then((entries) => {
        setAuditEntries(entries)
        setError(null)
      })
      .catch((err) => {
        setAuditEntries([])
        setError(err instanceof Error ? err.message : 'Failed to load audit logs')
      })
      .finally(() => {
        setAuditLoading(false)
      })
  }

  // Load initial return ID if provided
  useEffect(() => {
    if (initialReturnId) {
      handleSearch()
    }
  }, [initialReturnId])

  return (
    <Card>
      <CardHeader
        title={title}
        description={description}
      />
      <div className="px-5 pb-5 space-y-4">
        {/* Search input */}
        <div className="flex gap-2">
          <input
            type="text"
            value={searchId}
            onChange={(e) => setSearchId(e.target.value)}
            placeholder="Enter return request ID..."
            className="flex-1 rounded-lg border border-ink-200 bg-white px-3 py-2 text-sm text-ink-800 transition-colors duration-150 placeholder:text-ink-300 hover:border-ink-300 focus:border-accent-500 focus:outline-none focus:ring-2 focus:ring-accent-500/20"
            onKeyDown={(e) => {
              if (e.key === 'Enter') handleSearch()
            }}
          />
          <Button onClick={handleSearch} disabled={!searchId.trim() || auditLoading}>
            {auditLoading ? 'Loading...' : 'View Trail'}
          </Button>
        </div>

        {/* Error state */}
        {error ? (
          <div className="rounded-lg bg-red-50 border border-red-200 px-4 py-3">
            <p className="text-sm font-medium text-red-800">{error}</p>
          </div>
        ) : null}

        {/* Audit trail results */}
        {auditEntries.length > 0 || auditLoading ? (
          <div className="space-y-2">
            <p className="text-sm font-medium text-ink-700">Audit trail for {searchId}</p>
            <AuditTrail entries={auditEntries} loading={auditLoading} />
          </div>
        ) : !error && searchId ? (
          <p className="text-sm text-ink-500">
            No audit logs found for return request ID: {searchId}
          </p>
        ) : (
          <p className="text-sm text-ink-400">
            Enter a return request ID above to view its audit trail.
          </p>
        )}
      </div>
    </Card>
  )
}