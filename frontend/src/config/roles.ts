/**
 * CAP-19 — Role catalogue.
 * Single source of truth for the four platform personas plus their
 * routing + presentation metadata. Used by login cards, sidebar nav
 * and the top bar.
 */

export type RoleId = 'customer' | 'inspector' | 'analyst' | 'operations'

export interface RoleMeta {
  /** Stable identifier used in context + routing. */
  id: RoleId
  /** Short label rendered in nav + top bar. */
  label: string
  /** Full title used on login cards. */
  title: string
  /** One-line description of the persona's responsibility. */
  description: string
  /** Absolute dashboard path this role lands on. */
  path: string
  /** Short initials badge (e.g. "CU"). */
  initials: string
}

export const ROLES: readonly RoleMeta[] = [
  {
    id: 'customer',
    label: 'Customer',
    title: 'Customer',
    description: 'Raise return requests and track refund status.',
    path: '/customer',
    initials: 'CU',
  },
  {
    id: 'inspector',
    label: 'Inspector',
    title: 'Warehouse Inspector',
    description: 'Inspect returned items and grade their condition.',
    path: '/inspector',
    initials: 'WI',
  },
  {
    id: 'analyst',
    label: 'Analyst',
    title: 'Refund Analyst',
    description: 'Review claims and approve or reject refunds.',
    path: '/analyst',
    initials: 'RA',
  },
  {
    id: 'operations',
    label: 'Operations',
    title: 'Inventory Operator',
    description: 'Restock, dispose and reconcile returned inventory.',
    path: '/operations',
    initials: 'IO',
  },
] as const

/** Fast lookup of role metadata by id. */
export const ROLE_BY_ID: Readonly<Record<RoleId, RoleMeta>> = ROLES.reduce(
  (acc, role) => {
    acc[role.id] = role
    return acc
  },
  {} as Record<RoleId, RoleMeta>,
)
