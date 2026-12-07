import { createHash, createPrivateKey, sign } from 'node:crypto';
import { Buffer } from 'node:buffer';

export const hash = value => createHash('sha256').update(value).digest('hex');
const ID = /^[A-Za-z0-9_+=/:.\-]{1,512}$/;
export class VerificationError extends Error {
  constructor(code, status = 400) { super(code); this.code = code; this.status = status; }
}

export function configuration(env) {
  const environment = env.RVS_ENVIRONMENT;
  if (!['production', 'sandbox'].includes(environment) || !env.AMAZON_RVS_SHARED_SECRET || !env.ENTITLEMENT_PRIVATE_KEY_PEM) {
    throw new VerificationError('NOT_CONFIGURED', 503);
  }
  const key = createPrivateKey(env.ENTITLEMENT_PRIVATE_KEY_PEM.replace(/\\n/g, '\n'));
  if (key.asymmetricKeyType !== 'rsa' || key.asymmetricKeyDetails.modulusLength < 3072) throw new VerificationError('NOT_CONFIGURED', 503);
  return { environment, secret: env.AMAZON_RVS_SHARED_SECRET, key,
    sku: env.PREMIUM_SKU || 'moveventory_premium_lifetime',
    packageName: 'com.moveventory.app', allowBeta: env.ALLOW_AMAZON_BETA_RECEIPTS === 'true' };
}

export function validateReceipt(receipt, input, config, now) {
  if (!receipt || receipt.receiptId !== input.receiptId || receipt.productId !== config.sku || receipt.productType !== 'ENTITLED' ||
      !Number.isSafeInteger(receipt.purchaseDate) || receipt.purchaseDate <= 0 || receipt.purchaseDate > now + 60_000 ||
      !Object.hasOwn(receipt, 'cancelDate') || (receipt.cancelDate !== null && (!Number.isSafeInteger(receipt.cancelDate) || receipt.cancelDate < 0)) ||
      typeof receipt.testTransaction !== 'boolean' || typeof receipt.betaProduct !== 'boolean') {
    throw new VerificationError('INVALID_RECEIPT', 422);
  }
  // Production RVS also verifies Amazon publishing/reviewer transactions.
  // Its authenticated testTransaction flag does not make a receipt invalid.
  // LAT beta products remain opt-in on an isolated test deployment.
  if (config.environment === 'production' && receipt.betaProduct && !config.allowBeta) {
    throw new VerificationError('TEST_RECEIPT', 422);
  }
  return receipt.cancelDate === null;
}

// No database or household data is needed: RVS remains the source of truth.
// Each response is a short-lived signed lease bound to this app and Amazon user.
export async function verifyPurchase(input, config, { fetcher = fetch, now = Date.now() } = {}) {
  if (!input || typeof input.userId !== 'string' || typeof input.receiptId !== 'string' || !ID.test(input.userId) || !ID.test(input.receiptId) || input.sku !== config.sku ||
      Object.keys(input).some(k => !['userId', 'receiptId', 'sku'].includes(k))) throw new VerificationError('INVALID_REQUEST');
  const prefix = config.environment === 'sandbox' ? '/sandbox' : '';
  const url = `https://appstore-sdk.amazon.com${prefix}/version/1.0/verifyReceiptId/developer/${encodeURIComponent(config.secret)}/user/${encodeURIComponent(input.userId)}/receiptId/${encodeURIComponent(input.receiptId)}`;
  let result;
  try {
    result = await fetcher(url, { redirect: 'error', signal: AbortSignal.timeout(8000), headers: { accept: 'application/json' } });
  } catch { throw new VerificationError('VERIFICATION_UNAVAILABLE', 503); }
  let active;
  if ([400, 410, 497].includes(result.status)) active = false;
  else if (result.status !== 200) throw new VerificationError('VERIFICATION_UNAVAILABLE', 503);
  else {
    const bytes = await result.text();
    if (bytes.length > 32768) throw new VerificationError('VERIFICATION_UNAVAILABLE', 503);
    let receipt;
    try { receipt = JSON.parse(bytes); } catch { throw new VerificationError('VERIFICATION_UNAVAILABLE', 503); }
    active = validateReceipt(receipt, input, config, now);
  }
  const payload = { version: 1, packageName: config.packageName, sku: config.sku, userHash: hash(input.userId),
    receiptHash: hash(input.receiptId), active, environment: config.environment,
    issuedAt: now, expiresAt: now + (active ? 30 * 86400_000 : 86400_000) };
  const encoded = Buffer.from(JSON.stringify(payload)).toString('base64url');
  return { token: `${encoded}.${sign('RSA-SHA256', Buffer.from(encoded), config.key).toString('base64url')}` };
}
