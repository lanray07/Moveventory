// Disposable sandbox bridge for an owned USB-connected QA device only.
// No production shared secret or persistent signing key is accepted or needed.
import { createServer } from 'node:http';
import { generateKeyPairSync } from 'node:crypto';
import { configuration, verifyPurchase, VerificationError } from './lib/receipts.mjs';
const keys = generateKeyPairSync('rsa', { modulusLength: 3072 });
const config = configuration({ RVS_ENVIRONMENT: 'sandbox', AMAZON_RVS_SHARED_SECRET: 'Moveventory-disposable-sandbox-only',
  ENTITLEMENT_PRIVATE_KEY_PEM: keys.privateKey.export({ format:'pem', type:'pkcs8' }) });
const publicKey = keys.publicKey.export({ format:'der', type:'spki' }).toString('base64');
const port = 28767;
const stats = { requests:0, verified:0, failures:0, lastError:null };
let unavailable = false;
createServer(async (req, res) => {
  res.setHeader('Content-Type', 'application/json'); res.setHeader('Cache-Control', 'no-store');
  if (req.method === 'GET' && req.url === '/qa/status') return res.end(JSON.stringify({ sandboxOnly:true, ...stats }));
  if (req.method === 'POST' && req.url === '/qa/unavailable') { unavailable = true; return res.end('{}'); }
  if (req.method === 'POST' && req.url === '/qa/healthy') { unavailable = false; return res.end('{}'); }
  if (req.method !== 'POST' || req.url !== '/verify') { res.writeHead(404); return res.end('{}'); }
  try {
    stats.requests++;
    if (unavailable) throw new VerificationError('VERIFICATION_UNAVAILABLE', 503);
    const chunks = []; let size = 0;
    for await (const chunk of req) { size += chunk.length; if (size > 4096) throw new VerificationError('INVALID_REQUEST'); chunks.push(chunk); }
    const result = await verifyPurchase(JSON.parse(Buffer.concat(chunks).toString('utf8')), config);
    stats.verified++;
    res.end(JSON.stringify(result));
  } catch (error) {
    stats.failures++; stats.lastError = error instanceof VerificationError ? error.code : 'VERIFICATION_UNAVAILABLE';
    res.writeHead(error instanceof VerificationError ? error.status : 503);
    res.end(JSON.stringify({ error: error instanceof VerificationError ? error.code : 'VERIFICATION_UNAVAILABLE' }));
  }
}).listen(port, '127.0.0.1', () => console.log(JSON.stringify({ sandboxOnly:true, verifierUrl:`http://127.0.0.1:${port}/verify`, publicKey })));
