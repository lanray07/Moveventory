# Receipt verifier

Stateless Node.js 22+ verification service. It receives only Amazon user/receipt IDs and the configured SKU; it does not receive moving records. No database is required. Run `npm test` in this directory, or `node --test server/test/*.test.mjs` from the repository root.

Deploy the server directory as a separate project on an approved host. The Vercel entry point is api/verify.mjs, using the native POST Request/Response API. Confirm commercial-plan eligibility, request limits, region, log retention and a durable IP rate limit before production. The in-process limiter is only a secondary guard and is not shared between instances. Do not enable logging of RVS URLs: Amazon places its shared secret in the URL path.

## Cloudflare Workers deployment

The owner approved a free commercial-eligible host after the authenticated Vercel API confirmed Hobby. The connected Supabase organization already uses its two free active project slots; neither existing project was modified. `worker.mjs` and `wrangler.jsonc` prepare a separate stateless Cloudflare Worker at `/verify`. No database or household data is involved.

Run `npm ci --ignore-scripts`, `npm run worker:check` and `npm run worker:test` here. Pinned Wrangler/Miniflare exercise the actual workerd runtime with disposable in-memory keys and fully intercepted upstream traffic. `fetch_redirect_error` explicitly preserves the upstream redirect rejection used by the Node verifier. The runtime check is not a production RVS test.

The edge rate-limit binding permits approximately 30 requests per minute per hashed connecting IP within each Cloudflare location. It is shared by edge infrastructure rather than an individual JavaScript instance, but is not a strict global quota. A missing or failed binding denies verification. Worker observability is disabled to avoid application request logs; Cloudflare still processes infrastructure/network information. Review the account's data settings before launch.

Before deployment, confirm the account is on Workers Free and that `moveventory-receipts` does not exist. No paid plan, subscription, billing permission expansion or other existing Worker may be changed. Configure `AMAZON_RVS_SHARED_SECRET` and the separate `ENTITLEMENT_PRIVATE_KEY_PEM` using protected Worker secrets; keep the public parameters in wrangler.jsonc. Do not pass secrets in CLI arguments or commit them. Pin the resulting public HTTPS URL/key into the Android build only after deployed verification succeeds.

Workers Free has request/CPU limits and no paid upgrade is authorized. Validate actual deployed CPU behavior and outages before submission. A successful local dry run does not prove plan eligibility, a live endpoint or production purchasing. Sources: [Workers pricing](https://developers.cloudflare.com/workers/platform/pricing/), [limits](https://developers.cloudflare.com/workers/platform/limits/), [rate limiting](https://developers.cloudflare.com/workers/runtime-apis/bindings/rate-limit/).

## Server-only configuration

- AMAZON_RVS_SHARED_SECRET: the owner's Amazon RVS shared secret, stored as a protected hosting secret. Never in the APK, GitHub or chat.
- ENTITLEMENT_PRIVATE_KEY_PEM: a separate RSA-3072 or stronger signing key. Do not reuse the APK keystore. Keep an independent protected recovery copy.
- RVS_ENVIRONMENT: production or sandbox, configured by the operator rather than the request.
- PREMIUM_SKU: moveventory_premium_lifetime.
- ALLOW_AMAZON_BETA_RECEIPTS: false for a public production service. Only enable on an explicitly isolated test deployment with a separate key; do not point a published app at it.

The corresponding RSA SPKI public key, Base64 encoded without PEM headers, is pinned into the Android build. Key rotation requires an app update or an explicitly reviewed key-rotation design. The app refuses malformed/weak verification keys. The production APK must use HTTPS and the production public key; unconfigured builds keep purchasing unavailable.

The Vercel request path is POST /api/verify; the Worker uses POST /verify. Send application/json with userId, receiptId and sku. Successful responses contain a signed token. Definitive canceled/invalid receipts produce an inactive token. Upstream outages and configuration errors return a retryable error, never an active entitlement. Production RVS must authenticate every receipt, including Amazon publishing/reviewer transactions marked testTransaction. LAT beta products remain disabled by default and Cloud Sandbox uses a separate host/environment; release clients reject sandbox leases. Do not log request bodies or exception URLs. Response caching is disabled.

## Disposable local sandbox

`node server/dev-server.mjs` starts a loopback-only QA bridge on port 28767 with an ephemeral RSA key and a non-production sandbox secret. It prints only its public key and local URL. Its QA status/outage endpoints exist solely for device tests and are not deployed as production API routes. Closing it discards the key.

Build the debug app with the printed public URL/key. Debug builds permit cleartext only to 127.0.0.1 for an owned adb reverse tunnel; release builds do not include that network configuration and refuse HTTP. Use Amazon App Tester and the provided SKU fixture, preserving any existing fixture and test-user settings. The opt-in instrumentation journey uses Amazon User 3 for Moveventory, cancels only its matching receipt, and restores the previously selected user. If a previous interrupted run changed the selection, pass `-e billing_original_user 1` (or the actual original user number). Do not delete or reset another app’s transactions. Sandbox purchases are simulated and must never be described as charged production verification.

Sources: [Amazon RVS](https://developer.amazon.com/docs/in-app-purchasing/iap-rvs-for-android-apps), [RVS Cloud Sandbox](https://developer.amazon.com/docs/in-app-purchasing/rvs-cloud-sandbox), [Vercel Node runtime](https://vercel.com/docs/functions/runtimes/node-js).
