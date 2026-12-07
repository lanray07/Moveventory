import { configuration, verifyPurchase, VerificationError } from '../lib/receipts.mjs';

// Instance limits supplement the hosting firewall's durable IP limit.
// Never log receipts, identifiers, shared secrets or upstream RVS URLs.
const attempts = new Map();
const headers = { 'Cache-Control':'no-store', 'X-Content-Type-Options':'nosniff' };
const reply = (body, status) => Response.json(body, { status, headers });
export async function POST(request) {
  if (request.headers.get('content-type')?.split(';')[0].trim() !== 'application/json') return reply({ error:'INVALID_REQUEST' }, 400);
  if (Number(request.headers.get('content-length')) > 4096) return reply({ error:'REQUEST_TOO_LARGE' }, 413);
  const now = Date.now();
  const ip = request.headers.get('x-vercel-forwarded-for') || 'unknown';
  for (const [key, value] of attempts) if (now - value.start > 60_000) attempts.delete(key);
  const bucket = attempts.get(ip) || { start:now, count:0 };
  if ((attempts.size >= 2000 && !attempts.has(ip)) || ++bucket.count > 30) return reply({ error:'RATE_LIMITED' }, 429);
  attempts.set(ip, bucket);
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
    return reply(await verifyPurchase(body, configuration(process.env)), 200);
  } catch (error) {
    return reply({ error:error instanceof VerificationError ? error.code : 'VERIFICATION_UNAVAILABLE' }, error instanceof VerificationError ? error.status : 503);
  }
}
export function GET() { return new Response(null, { status:405, headers:{ ...headers, Allow:'POST' } }); }
