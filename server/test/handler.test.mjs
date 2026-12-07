import test from 'node:test';
import assert from 'node:assert/strict';
import { POST, GET } from '../api/verify.mjs';

test('HTTP boundary requires POST JSON, limits actual bytes and prevents response caching', async () => {
  assert.equal(GET().status, 405); assert.equal(GET().headers.get('allow'), 'POST');
  let response = await POST(new Request('https://example.invalid/api/verify', { method:'POST', body:'{}' }));
  assert.equal(response.status, 400);
  response = await POST(new Request('https://example.invalid/api/verify', { method:'POST', headers:{ 'content-type':'application/json' }, body:'x'.repeat(4097) }));
  assert.equal(response.status, 413); assert.equal(response.headers.get('cache-control'), 'no-store');
  response = await POST(new Request('https://example.invalid/api/verify', { method:'POST', headers:{ 'content-type':'application/json' }, body:'{bad' }));
  assert.equal(response.status, 400);
});
test('unconfigured hosting fails closed and exposes no credential diagnostics', async () => {
  const response = await POST(new Request('https://example.invalid/api/verify', { method:'POST', headers:{ 'content-type':'application/json' }, body:'{}' }));
  assert.equal(response.status, 503);
  assert.deepEqual(await response.json(), { error:'NOT_CONFIGURED' });
});
