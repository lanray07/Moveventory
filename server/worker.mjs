import { hash } from './lib/receipts.mjs';
import { handleVerification, reply } from './lib/http.mjs';

export default {
  async fetch(request, env) {
    if (new URL(request.url).pathname !== '/verify') return reply({ error:'NOT_FOUND' }, 404);
    // The edge supplies CF-Connecting-IP. Keep raw addresses out of limiter keys
    // and application logs. Missing/failed protection must never bypass limits.
    const address = request.headers.get('cf-connecting-ip');
    if (!env.RECEIPT_RATE_LIMIT?.limit || !address) return reply({ error:'NOT_CONFIGURED' }, 503);
    try {
      if (!(await env.RECEIPT_RATE_LIMIT.limit({ key:hash(address) })).success) return reply({ error:'RATE_LIMITED' }, 429);
    } catch { return reply({ error:'VERIFICATION_UNAVAILABLE' }, 503); }
    return handleVerification(request, env);
  }
};
