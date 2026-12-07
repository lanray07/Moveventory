# Receipt verifier

Stateless Node.js 22+ verification service. It receives only Amazon user/receipt IDs and the configured SKU; it does not receive moving records. No database is required. Run `npm test` in this directory, or `node --test server/test/*.test.mjs` from the repository root.

Deploy the server directory as a separate project on an approved host. The Vercel entry point is api/verify.mjs, using the native POST Request/Response API. Confirm commercial-plan eligibility, request limits, region, log retention and a durable IP rate limit before production. The in-process limiter is only a secondary guard and is not shared between instances. Do not enable logging of RVS URLs: Amazon places its shared secret in the URL path.

## Server-only configuration

- AMAZON_RVS_SHARED_SECRET: the owner's Amazon RVS shared secret, stored as a protected hosting secret. Never in the APK, GitHub or chat.
- ENTITLEMENT_PRIVATE_KEY_PEM: a separate RSA-3072 or stronger signing key. Do not reuse the APK keystore. Keep an independent protected recovery copy.
- RVS_ENVIRONMENT: production or sandbox, configured by the operator rather than the request.
- PREMIUM_SKU: moveventory_premium_lifetime.
- ALLOW_AMAZON_BETA_RECEIPTS: false for a public production service. Only enable on an explicitly isolated test deployment with a separate key; do not point a published app at it.

The corresponding RSA SPKI public key, Base64 encoded without PEM headers, is pinned into the Android build. Key rotation requires an app update or an explicitly reviewed key-rotation design. The app refuses malformed/weak verification keys. The production APK must use HTTPS and the production public key; unconfigured builds keep purchasing unavailable.

The request is POST /api/verify with application/json: userId, receiptId and sku. Successful responses contain a signed token. Definitive canceled/invalid receipts produce an inactive token. Upstream outages and configuration errors return a retryable error, never an active entitlement. Test receipts are rejected by the production configuration. Do not log request bodies or exception URLs. Response caching is disabled.

## Disposable local sandbox

`node server/dev-server.mjs` starts a loopback-only QA bridge on port 28767 with an ephemeral RSA key and a non-production sandbox secret. It prints only its public key and local URL. Its QA status/outage endpoints exist solely for device tests and are not deployed as production API routes. Closing it discards the key.

Build the debug app with the printed public URL/key. Debug builds permit cleartext only to 127.0.0.1 for an owned adb reverse tunnel; release builds do not include that network configuration and refuse HTTP. Use Amazon App Tester and the provided SKU fixture, preserving any existing fixture and test-user settings. Sandbox purchases are simulated and must never be described as charged production verification.

Sources: [Amazon RVS](https://developer.amazon.com/docs/in-app-purchasing/iap-rvs-for-android-apps), [RVS Cloud Sandbox](https://developer.amazon.com/docs/in-app-purchasing/rvs-cloud-sandbox), [Vercel Node runtime](https://vercel.com/docs/functions/runtimes/node-js).
