import config from '../config/config.js';

/**
 * HTTP client that forwards CRUD requests to the Spring Boot REST API.
 * Spring Boot persists data in the H2 in-memory database.
 *
 * When USE_SPRING_BOOT=true in .env, the returnService delegates here
 * instead of using the local in-memory store.
 */

const RETURNS_PATH = '/api/returns';

/**
 * Builds the full Spring Boot URL for a given path suffix.
 * @param {string} [suffix=''] - e.g. '/1' or '/1/status'
 */
function buildUrl(suffix = '') {
  return `${config.springBootUrl}${RETURNS_PATH}${suffix}`;
}

/**
 * Parses a fetch Response into JSON or throws a structured error.
 * @param {Response} response
 */
async function handleResponse(response) {
  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.includes('application/json');
  const body = isJson ? await response.json() : await response.text();

  if (!response.ok) {
    const error = new Error(
      typeof body === 'object' && body.message ? body.message : `Spring Boot request failed (${response.status})`,
    );
    error.status = response.status;
    error.body = body;
    throw error;
  }

  return body;
}

/**
 * Logs outbound Spring Boot calls for debugging and demos.
 * @param {string} method
 * @param {string} url
 * @param {unknown} [payload]
 */
function logOutbound(method, url, payload) {
  console.log(`[SpringBootClient] ${method} ${url}`, payload ? { payload } : '');
}

/** Spring Boot proxy client — one method per REST endpoint */
export const springBootClient = {
  /** GET /api/returns */
  async getAllReturns() {
    const url = buildUrl();
    logOutbound('GET', url);
    const response = await fetch(url);
    return handleResponse(response);
  },

  /** GET /api/returns/:id */
  async getReturnById(id) {
    const url = buildUrl(`/${id}`);
    logOutbound('GET', url);
    const response = await fetch(url);
    return handleResponse(response);
  },

  /** POST /api/returns */
  async createReturn(payload) {
    const url = buildUrl();
    logOutbound('POST', url, payload);
    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    });
    return handleResponse(response);
  },

  /** PUT /api/returns/:id/status */
  async updateStatus(id, stage) {
    const url = buildUrl(`/${id}/status`);
    logOutbound('PUT', url, { stage });
    const response = await fetch(url, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ stage }),
    });
    return handleResponse(response);
  },

  /**
   * DELETE is not yet implemented in Spring Boot.
   * This method exists so the service layer can call it when the endpoint is added.
   */
  async deleteReturn(id) {
    const url = buildUrl(`/${id}`);
    logOutbound('DELETE', url);
    const response = await fetch(url, { method: 'DELETE' });
    return handleResponse(response);
  },
};
