/**
 * In-memory data store used when Spring Boot is not configured or unavailable.
 * Mirrors the sample data seeded by Spring Boot's DataSeeder.java.
 */

/** @type {import('../services/returnService.js').ReturnRecord[]} */
let returns = [];
let nextId = 1;

/**
 * Seeds two sample return requests so GET /api/returns is never empty on startup.
 */
function seedSampleData() {
  const today = new Date();

  returns = [
    {
      id: nextId++,
      orderId: 'ORD-1001',
      itemId: 'ITEM-1',
      itemName: 'Wireless Headphones',
      reason: 'defective',
      requestedAt: formatDate(addDays(today, -3)),
      stage: 'RECEIVED',
      amount: 59.99,
    },
    {
      id: nextId++,
      orderId: 'ORD-1002',
      itemId: 'ITEM-7',
      itemName: 'Running Shoes',
      reason: 'wrong_size',
      requestedAt: formatDate(addDays(today, -1)),
      stage: 'REQUESTED',
      amount: 89.0,
    },
  ];

  console.log('[InMemoryStore] Seeded sample return requests:', returns.length);
}

/** @param {Date} date */
function formatDate(date) {
  return date.toISOString().slice(0, 10);
}

/** @param {Date} date @param {number} days */
function addDays(date, days) {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

// Seed on module load
seedSampleData();

/**
 * In-memory persistence layer — swap this for Spring Boot calls in production.
 */
export const inMemoryStore = {
  /** @returns {import('../services/returnService.js').ReturnRecord[]} */
  findAll() {
    return [...returns];
  },

  /**
   * @param {number} id
   * @returns {import('../services/returnService.js').ReturnRecord | undefined}
   */
  findById(id) {
    return returns.find((record) => record.id === id);
  },

  /**
   * @param {Omit<import('../services/returnService.js').ReturnRecord, 'id'>} data
   * @returns {import('../services/returnService.js').ReturnRecord}
   */
  create(data) {
    const record = { id: nextId++, ...data };
    returns.push(record);
    return record;
  },

  /**
   * @param {number} id
   * @param {Partial<import('../services/returnService.js').ReturnRecord>} updates
   * @returns {import('../services/returnService.js').ReturnRecord | undefined}
   */
  update(id, updates) {
    const index = returns.findIndex((record) => record.id === id);
    if (index === -1) return undefined;

    returns[index] = { ...returns[index], ...updates };
    return returns[index];
  },

  /**
   * @param {number} id
   * @returns {boolean} true if a record was removed
   */
  delete(id) {
    const index = returns.findIndex((record) => record.id === id);
    if (index === -1) return false;

    returns.splice(index, 1);
    return true;
  },
};
