// Uses the real workerd runtime and disposable in-memory signing material.
// All outbound traffic is intercepted; no Amazon or production secret is used.
import { Miniflare, convertV4MiniflareOptions } from 'miniflare';
import { generateKeyPairSync, verify } from 'node:crypto';
import assert from 'node:assert/strict';
import { writeFile } from 'node:fs/promises';
const keys = generateKeyPairSync('rsa', { modulusLength:3072 });
const now = Date.now();
let calls = 0;
const runtime = new Miniflare(convertV4MiniflareOptions({
  workers:[{
  name:'moveventory-worker-smoke',
  modules:true, scriptPath:'.wrangler/checked/worker.js',
  compatibilityDate:'2026-12-07', compatibilityFlags:['nodejs_compat','fetch_redirect_error'],
  bindings:{ RVS_ENVIRONMENT:'sandbox', AMAZON_RVS_SHARED_SECRET:'disposable-worker-fixture',
    ENTITLEMENT_PRIVATE_KEY_PEM:keys.privateKey.export({ type:'pkcs8', format:'pem' }) },
  ratelimits:{ RECEIPT_RATE_LIMIT:{ namespace_id:'143467003', simple:{ limit:30, period:60 } } },
  outboundService:async request => {
    const url = new URL(request.url);
    assert.equal(url.origin, 'https://appstore-sdk.amazon.com');
    assert.ok(url.pathname.startsWith('/sandbox/version/1.0/verifyReceiptId/'));
    calls++;
    return Response.json({ receiptId:'worker-fixture-receipt', productId:'moveventory_premium_lifetime', productType:'ENTITLED',
      purchaseDate:now-1000, cancelDate:null, testTransaction:true, betaProduct:false });
  }
  }, {
    name:'runtime-probe', modules:true,
    compatibilityDate:'2026-12-07', compatibilityFlags:['nodejs_compat','fetch_redirect_error'],
    script:`import { createPrivateKey } from 'node:crypto'; export default { async fetch(request, env) {
      try { const key = createPrivateKey(env.KEY); const unbound = fetch; let fetchCheck; try { await unbound('https://example.invalid/', {redirect:'error',signal:AbortSignal.timeout(8000),headers:{accept:'application/json'}}); fetchCheck='PASS'; } catch(error) { fetchCheck=error.message; } return Response.json({ kind:key.asymmetricKeyType, bits:key.asymmetricKeyDetails?.modulusLength, rate:await env.LIMIT.limit({key:'disposable-probe'}), fetchCheck }); }
      catch(error) { return Response.json({ local_fixture_error:error.message }); }
    } };`,
    bindings:{ KEY:keys.privateKey.export({type:'pkcs8',format:'pem'}) },
    outboundService:async () => Response.json({disposable:true}),
    ratelimits:{ LIMIT:{ namespace_id:'143467004', simple:{limit:30,period:60} } }
  }]
}));
try {
  const probe = await runtime.getWorker('runtime-probe');
  const runtimeChecks = await (await probe.fetch('https://example.invalid/')).json();
  assert.deepEqual(runtimeChecks, {kind:'rsa',bits:3072,rate:{success:true},fetchCheck:'PASS'});
  const response = await runtime.dispatchFetch('https://example.invalid/verify', {
    method:'POST', headers:{ 'content-type':'application/json', 'cf-connecting-ip':'192.0.2.10' },
    body:JSON.stringify({ userId:'worker-fixture-user', receiptId:'worker-fixture-receipt', sku:'moveventory_premium_lifetime' })
  });
  assert.equal(response.status, 200, JSON.stringify({ error:await response.clone().text(), rvs_calls:calls }));
  const { token } = await response.json();
  const [payload, signature] = token.split('.');
  assert.ok(verify('RSA-SHA256', Buffer.from(payload), keys.publicKey, Buffer.from(signature,'base64url')));
  const lease = JSON.parse(Buffer.from(payload,'base64url').toString());
  assert.equal(lease.environment, 'sandbox'); assert.equal(lease.active, true); assert.equal(calls,1);
  assert.equal(lease.expiresAt-lease.issuedAt,30*86400_000);
  const report = { status:'PASS', runtime:'Cloudflare workerd via pinned Miniflare',
    mocked_outbound_rvs:true, production_credentials_used:false,
    checks:['edge rate-limit binding','bounded HTTP handler','RSA-3072 key import/signing','Node verifies Worker signature','isolated sandbox environment','30-day lease maximum'] };
  await writeFile('../deliverables/validation/cloudflare-worker-smoke.json',JSON.stringify(report,null,2)+'\n');
  console.log('PASS: real Worker runtime, disposable credentials and intercepted RVS; no production purchase claimed.');
} finally { await runtime.dispose(); }
