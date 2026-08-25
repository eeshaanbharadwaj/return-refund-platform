import { returnService } from '../services/returnService.js';
import {
  parseIdParam,
  validateCreateReturn,
  validateUpdateStatus,
} from '../utils/validation.js';

/**
 * returnController — HTTP layer.
 *
 * Each handler:
 *  1. Validates the incoming request
 *  2. Delegates to returnService (business logic)
 *  3. Sends the appropriate HTTP status + JSON body
 *  4. Forwards errors to the global error handler via next()
 */

/**
 * GET /api/returns
 * Returns every return request as a JSON array.
 */
export async function getAllReturns(req, res, next) {
  try {
    const returns = await returnService.getAllReturns();
    console.log('[ReturnController] GET /api/returns — count:', returns.length);
    res.status(200).json(returns);
  } catch (error) {
    next(error);
  }
}

/**
 * GET /api/returns/:id
 * Returns a single return request by id.
 */
export async function getReturnById(req, res, next) {
  try {
    const parsed = parseIdParam(req.params.id);
    if ('error' in parsed) {
      return res.status(400).json(buildErrorBody(400, 'Bad Request', parsed.error));
    }

    const record = await returnService.getReturnById(parsed.id);
    console.log('[ReturnController] GET /api/returns/:id — found id:', parsed.id);
    res.status(200).json(record);
  } catch (error) {
    next(error);
  }
}

/**
 * POST /api/returns
 * Creates a new return request. Backend sets id, requestedAt, and initial stage.
 */
export async function createReturn(req, res, next) {
  try {
    const validationErrors = validateCreateReturn(req.body);
    if (validationErrors) {
      console.warn('[ReturnController] POST /api/returns — validation failed:', validationErrors);
      return res.status(400).json({
        timestamp: new Date().toISOString(),
        status: 400,
        error: 'Bad Request',
        messages: validationErrors,
      });
    }

    const created = await returnService.createReturn(req.body);
    console.log('[ReturnController] POST /api/returns — created id:', created.id);
    res.status(201).json(created);
  } catch (error) {
    next(error);
  }
}

/**
 * PUT /api/returns/:id/status
 * Updates the lifecycle stage of an existing return request.
 */
export async function updateStatus(req, res, next) {
  try {
    const parsed = parseIdParam(req.params.id);
    if ('error' in parsed) {
      return res.status(400).json(buildErrorBody(400, 'Bad Request', parsed.error));
    }

    const validationErrors = validateUpdateStatus(req.body);
    if (validationErrors) {
      console.warn('[ReturnController] PUT status — validation failed:', validationErrors);
      return res.status(400).json({
        timestamp: new Date().toISOString(),
        status: 400,
        error: 'Bad Request',
        messages: validationErrors,
      });
    }

    const updated = await returnService.updateStatus(parsed.id, req.body.stage);
    console.log('[ReturnController] PUT /api/returns/:id/status — updated id:', parsed.id);
    res.status(200).json(updated);
  } catch (error) {
    next(error);
  }
}

/**
 * DELETE /api/returns/:id
 * Removes a return request (available in in-memory mode; proxy mode pending Spring Boot support).
 */
export async function deleteReturn(req, res, next) {
  try {
    const parsed = parseIdParam(req.params.id);
    if ('error' in parsed) {
      return res.status(400).json(buildErrorBody(400, 'Bad Request', parsed.error));
    }

    await returnService.deleteReturn(parsed.id);
    console.log('[ReturnController] DELETE /api/returns/:id — deleted id:', parsed.id);
    res.status(204).send();
  } catch (error) {
    next(error);
  }
}

/**
 * Builds a consistent error JSON body (mirrors Spring Boot GlobalExceptionHandler).
 * @param {number} status
 * @param {string} error
 * @param {string} message
 */
function buildErrorBody(status, error, message) {
  return {
    timestamp: new Date().toISOString(),
    status,
    error,
    message,
  };
}

