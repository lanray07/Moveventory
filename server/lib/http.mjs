import { configuration, verifyPurchase, VerificationError } from './receipts.mjs';
import { Buffer } from 'node:buffer';

const headers = { 'Cache-Control':'no-store', 'X-Content-Type-Options':'nosniff' };
export const reply = (body, status) => Response.json(body, { status, headers });
export const methodNotAllowed = () => new Response(null, { status:405, headers:{ ...headers, Allow:'POST' } });

export async function handleVerification(request, environment) {
  if (request.method !== 'POST') return methodNotAllowed();
  if (request.headers.get('content-type')?.split(';')[0].trim() !== 'application/json') return reply({ error:'INVALID_REQUEST' }, 400);
  if (Number(request.headers.get('content-length')) > 4096) return reply({ error:'REQUEST_TOO_LARGE' }, 413);
  try {
    const reader = request.body?.getReader();
    if (!reader) throw new VerificationError('INVALID_REQUEST');
    const chunks = []; let size = 0;
    try {
      while (true) {
        const { value, done } = await reader.read(); if (done) break;
        size += value.byteLength;
        if (size > 4096) { await reader.cancel(); throw new VerificationError('REQUEST_TOO_LARGE', 413); }
        chunks.push(Buffer.from(value));
      }
    } finally { reader.releaseLock(); }
    let body;
    try { body = JSON.parse(Buffer.concat(chunks).toString('utf8')); }
    catch { throw new VerificationError('INVALID_REQUEST'); }
    return reply(await verifyPurchase(body, configuration(environment)), 200);
  } catch (error) {
    return reply({ error:error instanceof VerificationError ? error.code : 'VERIFICATION_UNAVAILABLE' }, error instanceof VerificationError ? error.status : 503);
  }
}
