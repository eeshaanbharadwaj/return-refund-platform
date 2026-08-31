import config from '../config/config.js';
import { inMemoryStore } from '../data/inMemoryStore.js';
import { springBootClient } from './springBootClient.js';

/**
 * @typedef {Object} ReturnRecord
 * @property {number} id
 * @property {string} orderId
 * @property {string} itemId
 * @property {string} itemName
 * @property {string} reason
 * @property {string} requestedAt - ISO date string (YYYY-MM-DD)
 * @property {string} stage
 * @property {number} amount
 */

/**
 * @typedef {Object} CreateReturnInput
 * @property {string} orderId
 * @property {string} itemId
 * @property {string} itemName
 * @property {string} reason
 * @property {number} amount
 */

/**
 * Custom error for missing return records (maps to HTTP 404).
 */
export class ReturnNotFoundError extends Error {
  /**
   * @param {number} id
   */
  constructor(id) {
    super(`Return request not found with id: ${id}`);
    this.name = 'ReturnNotFoundError';
    this.status = 404;
  }
}

/**
 * Custom error for Spring Boot proxy failures.
 */
export class UpstreamServiceError extends Error {
  /**
   * @param {string} message
   * @param {number} [status=502]
   * @param {unknown} [body]
   */
  constructor(message, status = 502, body = null) {
    super(message);
    this.name = 'UpstreamServiceError';
    this.status = status;
    this.body = body;
  }
}

/**
 * Business-logic layer for return requests.
 *
 * Routes each operation to either:
 *  - springBootClient (when USE_SPRING_BOOT=true) → Spring Boot + H2 DB
 *  - inMemoryStore (default) → local in-memory data for standalone demos
 */
export const returnService = {
  /** @returns {Promise<ReturnRecord[]>} */
  async getAllReturns() {
    if (config.useSpringBoot) {
      return proxyCall(() => springBootClient.getAllReturns());
    }

    console.log('[ReturnService] getAllReturns — in-memory store');
    return inMemoryStore.findAll();
  },

  /**
   * @param {number} id
   * @returns {Promise<ReturnRecord>}
   */
  async getReturnById(id) {
    if (config.useSpringBoot) {
      return proxyCall(() => springBootClient.getReturnById(id));
    }

    console.log('[ReturnService] getReturnById — id:', id);
    const record = inMemoryStore.findById(id);
    if (!record) throw new ReturnNotFoundError(id);
    return record;
  },

  /**
   * @param {CreateReturnInput} input
   * @returns {Promise<ReturnRecord>}
   */
  async createReturn(input) {
    if (config.useSpringBoot) {
      return proxyCall(() => springBootClient.createReturn(input));
    }

    console.log('[ReturnService] createReturn — orderId:', input.orderId);

    /** @type {Omit<ReturnRecord, 'id'>} */
    const record = {
      orderId: input.orderId,
      itemId: input.itemId,
      itemName: input.itemName,
      reason: input.reason,
      amount: input.amount,
      stage: 'REQUESTED',
      requestedAt: new Date().toISOString().slice(0, 10),
    };

    return inMemoryStore.create(record);
  },

  /**
   * @param {number} id
   * @param {string} stage
   * @returns {Promise<ReturnRecord>}
   */
  async updateStatus(id, stage) {
    if (config.useSpringBoot) {
      return proxyCall(() => springBootClient.updateStatus(id, stage));
    }

    console.log('[ReturnService] updateStatus — id:', id, 'stage:', stage);
    const updated = inMemoryStore.update(id, { stage });
    if (!updated) throw new ReturnNotFoundError(id);
    return updated;
  },

  /**
   * @param {number} id
   * @returns {Promise<void>}
   */
  async deleteReturn(id) {
    if (config.useSpringBoot) {
      try {
        await proxyCall(() => springBootClient.deleteReturn(id));
        return;
      } catch (error) {
        // Spring Boot does not expose DELETE yet — surface a clear message
        if (error.status === 404 || error.status === 405 || error.status === 501) {
          throw new UpstreamServiceError(
            'DELETE is not yet implemented on the Spring Boot backend. Use in-memory mode or add the endpoint in Java.',
            501,
          );
        }
        throw error;
      }
    }

    console.log('[ReturnService] deleteReturn — id:', id);
    const deleted = inMemoryStore.delete(id);
    if (!deleted) throw new ReturnNotFoundError(id);
  },
};

/**
 * Wraps Spring Boot fetch calls and normalises upstream errors.
 * @param {() => Promise<unknown>} fn
 */
async function proxyCall(fn) {
  try {
    console.log('[ReturnService] Proxying request to Spring Boot at', config.springBootUrl);
    return await fn();
  } catch (error) {
    console.error('[ReturnService] Spring Boot proxy error:', error.message);

    if (error.status === 404) {
      throw new ReturnNotFoundError(extractIdFromMessage(error.message));
    }

    throw new UpstreamServiceError(
      error.message || 'Failed to reach Spring Boot backend',
      error.status || 502,
      error.body,
    );
  }
}

/**
 * Attempts to pull a numeric id from a Spring Boot error message.
 * @param {string} message
 * @returns {number}
 */
function extractIdFromMessage(message) {
  const match = message.match(/id:\s*(\d+)/i);
  return match ? Number(match[1]) : 0;
}
