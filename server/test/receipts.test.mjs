import test from 'node:test';
import assert from 'node:assert/strict';
import { generateKeyPairSync, verify } from 'node:crypto';
import { configuration, verifyPurchase, validateReceipt, hash } from '../lib/receipts.mjs';

const keys = generateKeyPairSync('rsa', { modulusLength: 3072 });
const env = { RVS_ENVIRONMENT: 'production', AMAZON_RVS_SHARED_SECRET: 'disposable-test-secret',
  ENTITLEMENT_PRIVATE_KEY_PEM: keys.privateKey.export({ format: 'pem', type: 'pkcs8' }) };
const config = configuration(env);
const now = 1_800_000_000_000;
const input = { userId: 'test-user', receiptId: 'test-receipt', sku: config.sku };
const receipt = { receiptId: input.receiptId, productId: config.sku, productType: 'ENTITLED',
  purchaseDate: now - 1000, cancelDate: null, testTransaction: false, betaProduct: false };
const response = (body, status = 200) => ({ status, text: async () => JSON.stringify(body) });

test('active RVS receipt creates a verifiable app/account/receipt-bound offline lease', async () => {
  let requested;
  const { token } = await verifyPurchase(input, config, { now, fetcher: async (url, options) => {
    requested = url; assert.equal(options.redirect, 'error'); return response(receipt);
  } });
  assert.match(requested, /^https:\/\/appstore-sdk.amazon.com\/version\/1.0\//);
  const [payload, signature] = token.split('.');
  assert(verify('RSA-SHA256', Buffer.from(payload), keys.publicKey, Buffer.from(signature, 'base64url')));
  const decoded = JSON.parse(Buffer.from(payload, 'base64url'));
  assert.equal(decoded.active, true); assert.equal(decoded.userHash, hash(input.userId)); assert.equal(decoded.receiptHash, hash(input.receiptId));
  assert.equal(decoded.packageName, 'com.moveventory.app'); assert.equal(decoded.expiresAt - now, 30 * 86400_000);
  assert(!token.includes(env.AMAZON_RVS_SHARED_SECRET)); assert(!Buffer.from(payload, 'base64url').includes(Buffer.from(input.userId)));
});
test('wrong product/type/receipt, future purchase, missing cancellation field and LAT products never unlock production', () => {
  for (const change of [{ productId: 'other' }, { productType: 'CONSUMABLE' }, { receiptId: 'other' },
    { purchaseDate: now + 90_000 }, { cancelDate: undefined }, { betaProduct: true }]) {
    assert.throws(() => validateReceipt({ ...receipt, ...change }, input, config, now));
  }
});

test('Amazon-attested publishing transactions work through production RVS without accepting a sandbox endpoint', async () => {
  const { token } = await verifyPurchase(input, config, { now, fetcher:async url => {
    assert.match(url, /^https:\/\/appstore-sdk.amazon.com\/version\/1.0\//);
    assert.ok(!url.includes('/sandbox/'));
    return response({ ...receipt, testTransaction:true, betaProduct:false });
  } });
  const [payload, signature] = token.split('.');
  assert.ok(verify('RSA-SHA256', Buffer.from(payload), keys.publicKey, Buffer.from(signature,'base64url')));
  const lease = JSON.parse(Buffer.from(payload,'base64url'));
  assert.equal(lease.active,true); assert.equal(lease.environment,'production');
});
test('cancellation and RVS 400/410/497 return signed inactive leases; infrastructure errors do not revoke', async () => {
  for (const result of [response({ ...receipt, cancelDate: now }), ...[400,410,497].map(code => response({}, code))]) {
    const { token } = await verifyPurchase(input, config, { now, fetcher: async () => result });
    assert.equal(JSON.parse(Buffer.from(token.split('.')[0], 'base64url')).active, false);
  }
  for (const code of [429, 496, 500]) await assert.rejects(verifyPurchase(input, config, { now, fetcher: async () => response({}, code) }));
});
test('malformed requests, redirects/network errors and invalid JSON fail closed', async () => {
  for (const body of [{ ...input, userId: 123 }, { ...input, receiptId: 'bad\nvalue' }, { ...input, sku: 'other' }, { ...input, endpoint: 'https://evil.invalid' }]) {
    await assert.rejects(verifyPurchase(body, config, { now, fetcher: async () => response(receipt) }));
  }
  await assert.rejects(verifyPurchase(input, config, { now, fetcher: async () => { throw Error('never logged'); } }));
  await assert.rejects(verifyPurchase(input, config, { now, fetcher: async () => ({ status:200, text:async () => '{broken' }) }));
  await verifyPurchase({ ...input, userId: '../other' }, config, { now, fetcher: async url => {
    assert(url.includes('/user/..%2Fother/receiptId/')); return response(receipt);
  } });
});
test('sandbox uses an isolated upstream path and marks its lease environment', async () => {
  const sandbox = configuration({ ...env, RVS_ENVIRONMENT: 'sandbox' });
  const { token } = await verifyPurchase(input, sandbox, { now, fetcher: async url => { assert.match(url, /\.com\/sandbox\/version\//); return response({ ...receipt, testTransaction:true }); } });
  assert.equal(JSON.parse(Buffer.from(token.split('.')[0], 'base64url')).environment, 'sandbox');
});
test('missing server-only credentials fail closed', () => {
  assert.throws(() => configuration({}));
  assert.throws(() => configuration({ ...env, RVS_ENVIRONMENT: 'unknown' }));
});
