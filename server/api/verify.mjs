import { handleVerification, methodNotAllowed, reply } from '../lib/http.mjs';

// Instance limits supplement the hosting firewall's durable IP limit.
// Never log receipts, identifiers, shared secrets or upstream RVS URLs.
const attempts = new Map();
export async function POST(request) {
  const now = Date.now();
  const ip = request.headers.get('x-vercel-forwarded-for') || 'unknown';
  for (const [key, value] of attempts) if (now - value.start > 60_000) attempts.delete(key);
  const bucket = attempts.get(ip) || { start:now, count:0 };
  if ((attempts.size >= 2000 && !attempts.has(ip)) || ++bucket.count > 30) return reply({ error:'RATE_LIMITED' }, 429);
  attempts.set(ip, bucket);
  return handleVerification(request, process.env);
}
export const GET = methodNotAllowed;
