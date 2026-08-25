import { Router } from 'express';
import {
  createReturn,
  deleteReturn,
  getAllReturns,
  getReturnById,
  updateStatus,
} from '../controllers/returnController.js';

/**
 * returnRoutes — maps HTTP verbs + paths to controller handlers.
 *
 * All routes are mounted under /api/returns in server.js.
 *
 * | Method | Path              | Handler        |
 * |--------|-------------------|----------------|
 * | GET    | /                 | getAllReturns  |
 * | GET    | /:id              | getReturnById  |
 * | POST   | /                 | createReturn   |
 * | PUT    | /:id/status       | updateStatus   |
 * | DELETE | /:id              | deleteReturn   |
 */
const router = Router();

router.get('/', getAllReturns);
router.get('/:id', getReturnById);
router.post('/', createReturn);
router.put('/:id/status', updateStatus);
router.delete('/:id', deleteReturn);

export default router;
