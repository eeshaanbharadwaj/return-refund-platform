/**
 * Runs the mock return/refund lifecycle against locally running services.
 * Usage: node scripts/smoke-test.js
 */

const backendUrl = process.env.BACKEND_URL || 'http://localhost:8080';
const feedbackUrl = process.env.FEEDBACK_URL || 'http://localhost:8084';
const runId = Date.now();

async function request(url, options = {}) {
  let response;
  try {
    response = await fetch(url, options);
  } catch (error) {
    throw new Error(`Request failed for ${url}: ${error.message}`);
  }

  const text = await response.text();
  let body = null;
  if (text) {
    try {
      body = JSON.parse(text);
    } catch {
      body = text;
    }
  }

  if (!response.ok) {
    const detail = typeof body === 'string' ? body : JSON.stringify(body);
    throw new Error(`${options.method || 'GET'} ${url} returned ${response.status}: ${detail}`);
  }

  return body;
}

function jsonOptions(method, body) {
  return {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  };
}

async function run() {
  console.log('Starting mock return/refund smoke test...');

  await request(`${backendUrl}/actuator/health`);
  await request(`${feedbackUrl}/actuator/health`);
  console.log('Backend and feedback services are healthy');

  const created = await request(`${backendUrl}/api/returns`, jsonOptions('POST', {
    orderId: `SMOKE-ORDER-${runId}`,
    itemId: `SMOKE-ITEM-${runId}`,
    itemName: 'Smoke test product',
    reason: 'defective',
    amount: 49.99,
  }));
  const returnId = created.id;
  if (!returnId || created.stage !== 'REQUESTED') {
    throw new Error(`Create step returned an unexpected response: ${JSON.stringify(created)}`);
  }
  console.log(`Created return ${returnId}`);

  const received = await request(
    `${backendUrl}/api/returns/${returnId}/status`,
    jsonOptions('PUT', { stage: 'RECEIVED' }),
  );
  if (received.stage !== 'RECEIVED') throw new Error('Receipt step did not produce RECEIVED');

  const inspected = await request(
    `${backendUrl}/api/returns/${returnId}/inspection`,
    jsonOptions('PUT', { condition: 'GOOD', disposition: 'RESALE' }),
  );
  if (inspected.stage !== 'INSPECTED') throw new Error('Inspection step did not produce INSPECTED');

  const approved = await request(
    `${backendUrl}/api/returns/${returnId}/decision`,
    jsonOptions('PUT', { decision: 'APPROVE' }),
  );
  if (approved.stage !== 'REFUND_APPROVED' || approved.refundStatus !== 'APPROVED') {
    throw new Error(`Approval step returned an unexpected response: ${JSON.stringify(approved)}`);
  }

  const callback = await request(
    `${backendUrl}/api/returns/${returnId}/refund-callback`,
    jsonOptions('POST', {
      transactionId: `smoke-txn-${runId}`,
      idempotencyKey: `smoke-key-${runId}`,
      status: 'SUCCESS',
      providerMessage: 'Smoke test payment callback',
    }),
  );
  if (callback.stage !== 'REFUNDED' || callback.refundStatus !== 'PAID') {
    throw new Error(`Callback step returned an unexpected response: ${JSON.stringify(callback)}`);
  }

  const feedback = await request(`${feedbackUrl}/api/feedback`, jsonOptions('POST', {
    returnRequestId: returnId,
    orderId: created.orderId,
    itemName: created.itemName,
    rating: 5,
    comment: 'Smoke test feedback',
  }));
  if (feedback.returnRequestId !== returnId) {
    throw new Error(`Feedback step returned an unexpected response: ${JSON.stringify(feedback)}`);
  }

  const finalReturn = await request(`${backendUrl}/api/returns/${returnId}`);
  if (finalReturn.stage !== 'REFUNDED' || finalReturn.refundStatus !== 'PAID') {
    throw new Error(`Final verification returned an unexpected response: ${JSON.stringify(finalReturn)}`);
  }

  console.log(`Smoke test passed for ${returnId}: REQUESTED -> RECEIVED -> INSPECTED -> REFUND_APPROVED -> REFUNDED`);
}

run().catch((error) => {
  console.error(`Smoke test failed: ${error.message}`);
  process.exitCode = 1;
});
