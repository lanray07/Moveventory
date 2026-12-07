import test from 'node:test';
import assert from 'node:assert/strict';
import worker from '../worker.mjs';

const request = () => new Request('https://example.invalid/verify', {
  method:'POST', headers:{ 'Content-Type':'application/json', 'CF-Connecting-IP':'192.0.2.10' }, body:'{}'
});

test('Worker requires edge rate protection and redacts limiter failures', async () => {
  assert.equal((await worker.fetch(request(), {})).status, 503);
  assert.equal((await worker.fetch(request(), { RECEIPT_RATE_LIMIT:{ limit:async () => ({ success:false }) } })).status, 429);
  const failed = await worker.fetch(request(), { RECEIPT_RATE_LIMIT:{ limit:async () => { throw new Error('private host diagnostics'); } } });
  assert.equal(failed.status, 503);
  assert.deepEqual(await failed.json(), { error:'VERIFICATION_UNAVAILABLE' });
});

test('Worker hashes edge addresses, rejects unrelated paths and fails closed without secrets', async () => {
  let key;
  const env = { RECEIPT_RATE_LIMIT:{ limit:async input => { key=input.key; return { success:true }; } } };
  const response = await worker.fetch(request(), env);
  assert.equal(response.status, 503); assert.deepEqual(await response.json(), { error:'NOT_CONFIGURED' });
  assert.match(key, /^[a-f0-9]{64}$/); assert.ok(!key.includes('192.0.2.10'));
  assert.equal((await worker.fetch(new Request('https://example.invalid/anything'), env)).status, 404);
  assert.equal((await worker.fetch(new Request('https://example.invalid/verify', { headers:{'CF-Connecting-IP':'192.0.2.10'} }), env)).status, 405);
});
