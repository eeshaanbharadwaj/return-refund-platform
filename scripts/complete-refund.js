/**
 * Script to complete refund process by simulating payment gateway callback
 * Usage: node scripts/complete-refund.js <return-id>
 */

const http = require('http');

const returnId = process.argv[2];

if (!returnId) {
  console.error('Usage: node scripts/complete-refund.js <return-id>');
  console.error('Example: node scripts/complete-refund.js 507f1f77bcf86cd799439011');
  process.exit(1);
}

const transactionId = `txn_${Date.now()}`;
const idempotencyKey = `key_${Date.now()}`;

const postData = JSON.stringify({
  transactionId: transactionId,
  idempotencyKey: idempotencyKey,
  status: 'SUCCESS',
  providerMessage: 'Payment processed successfully'
});

const options = {
  hostname: 'localhost',
  port: 8080,
  path: `/api/returns/${returnId}/refund-callback`,
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Content-Length': Buffer.byteLength(postData)
  }
};

const req = http.request(options, (res) => {
  let data = '';

  res.on('data', (chunk) => {
    data += chunk;
  });

  res.on('end', () => {
    if (res.statusCode === 200) {
      console.log('✅ Refund completed successfully!');
      console.log('Response:', JSON.parse(data));
    } else {
      console.error('❌ Failed to complete refund');
      console.error('Status:', res.statusCode);
      console.error('Response:', data);
    }
  });
});

req.on('error', (error) => {
  console.error('❌ Error:', error.message);
});

req.write(postData);
req.end();