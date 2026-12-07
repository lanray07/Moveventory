# Premium billing

The owner approved £7.99 once for lifetime Premium on 7 December 2026. Amazon's entitlement SKU is `moveventory_premium_lifetime`; the app download remains Free. See PREMIUM_OFFER.json for the exact free limits. Amazon’s In-App Items dashboard shows the product Approved after Submit to Test and Live on 7 December 2026. This does not establish app approval or a successful charged purchase.

## Implementation

Appstore SDK 3.0.9 supplies the current account, product details, purchase callbacks and paginated restore updates. Purchases are offered only after Amazon returns the expected entitlement product and its price. Missing configuration, unsupported stores, pending approvals, failed calls and verification outages have localized states. The Android app does not contain an Amazon shared secret or an entitlement-signing private key.

The HTTPS server validates the app-specific Amazon user/receipt pair with RVS. It checks SKU, ENTITLED type, receipt ID, purchase date, cancellation and test flags before issuing a signed account/receipt-bound lease. Production RVS authenticates Amazon publishing/reviewer transactions too; its testTransaction flag is not a reason to reject a valid review purchase. LAT beta products remain disabled by default. Cloud Sandbox uses a separate upstream host/environment, and release clients reject sandbox leases. The client verifies the RSA signature, app/SKU/account/receipt binding, environment and expiry. Only successful verification grants Premium and notifies fulfillment.

The local lease is AES-GCM encrypted with an Android Keystore key, excluded from Android backup, and valid for up to 30 days offline. A cached verified lease can bridge a temporary outage. Missing or invalid verification does not grant access. Account changes and revoked receipts clear access. A shared cache revision prevents late background writes from undoing deletion or account changes. This is a local software access control, not protection against a compromised device.

Free users can create one active project and up to 20 non-archived boxes per project, use basic Finder/voice and preview labels. Advanced Finder filters/saved searches, QR scanning, label export/printing, insights and professional reports use Premium. Existing records remain readable/editable after access loss, including over-limit records. Basic inventory CSV export and encrypted backup/restore remain free. Restoring existing records does not delete or truncate data to meet free limits.

## Production configuration

1. Obtain approval for an HTTPS verification host and confirm that its plan permits this commercial use. No paid upgrade is authorized automatically.
2. Configure the server-only values described in server/README.md. Keep production and sandbox hosts/keys separate. Apply a durable hosting firewall rate limit and review infrastructure log retention.
3. Export only the public HTTPS verifier URL and RSA public key into the Android Gradle process as MOVEVENTORY_BILLING_VERIFIER_URL and MOVEVENTORY_BILLING_PUBLIC_KEY. Amazon's separate app-specific public authentication key is in app/src/main/assets/AppstoreAuthenticationKey.pem.
4. Run :app:validateProductionBilling before preparing an owner-signed production candidate. This checks configuration syntax, not deployed behavior. Verify the deployed service, sandbox/LAT flows, refunds, account switching and offline recovery. Do not sell an unverified integration.
5. Rebuild, rerun relevant device checks and regenerate screenshots from that build. The previous signed 0.5.0 APK does not contain this billing implementation and must not be submitted as the paid-feature build.

The production service is deployed at https://moveventory-receipts.lanraybanks.workers.dev/verify. BILLING_PUBLIC_CONFIG.json records the public verification key and endpoint. Both server secrets are encrypted hosting variables, outside the Android APK and GitHub. The production-configured 0.6.0 APK uses this URL and public key. Real HTTPS verification of an intentionally invalid receipt passed on the Fire tablet; this proves connectivity and signature handling, not an active purchase.

The authenticated Vercel API confirmed Hobby, which is restricted to [non-commercial personal use](https://vercel.com/docs/plans/hobby), so deployment stopped under the owner's no-upgrade instruction. The owner then approved a free commercial-eligible host. Cloudflare Workers Free ($0) was confirmed in the signed-in dashboard before deployment. No paid upgrade or expanded billing permission occurred. Application logs/traces are disabled. The edge limiter allows 30 requests per 60 seconds per hashed IP (Cloudflare counters are approximate); live rejection and signed inactive responses were checked. The Supabase organization's existing projects were left unchanged.

Amazon App Tester with live RVS Cloud Sandbox passed purchase, restore and outage scenarios separately. A charged production purchase, LAT, real refund/revocation and production account-switch journeys remain unverified. Authenticated Amazon publishing/reviewer receipts are accepted through production RVS; LAT beta receipts are rejected by default. These boundaries must not be represented as completed production purchase tests.

## Testing boundaries

JVM tests exercise signed lease bindings, tampering, expiry, sandbox rejection and free limits. Server tests cover RVS validation, cancellation, upstream failures, request-size limits and missing secrets. Device tests cover repository limits and stale cache writes. Feature/screenshot fixtures explicitly set a test entitlement inside the instrumentation APK; they do not prove purchasing.

AmazonSandboxInstrumentedTest requires the explicit billing_sandbox=true instrumentation argument, a debug build pointed at the local disposable bridge, App Tester, its JSON fixture and Amazon's documented sandbox-mode flag. It must run on an owned QA device with a fresh test purchase for this SKU. It exercises Amazon App Tester and live RVS Cloud Sandbox, not a real charged production purchase. Restore the original device fixture/user/sandbox flag and remove only the QA tunnel afterward. Never reset other apps' App Tester transactions.

Official references: [SDK integration](https://developer.amazon.com/docs/appstore-sdk/integrate-appstore-sdk), [IAP callbacks](https://developer.amazon.com/docs/in-app-purchasing/iap-implement-iap), [RVS fields](https://developer.amazon.com/docs/in-app-purchasing/iap-rvs-for-android-apps), [App Tester setup](https://developer.amazon.com/docs/in-app-purchasing/iap-install-and-configure-app-tester), [App Tester guide](https://developer.amazon.com/docs/in-app-purchasing/iap-app-tester-user-guide).

## 0.6.1 refund follow-up

The client now handles a cancelled SDK receipt without waiting for RVS and revokes only the matching cached receipt. An older refunded purchase cannot remove a newer repurchase during restore. The focused regression failed before this fix and passed afterward. Extended App Tester/live Cloud Sandbox purchase, restore, outage and cancellation checks passed in 17.851 seconds; see PURCHASE_PRINT_QA.md and deliverables/validation/purchase-print. This does not establish a real charged purchase or real refund. The signed 0.6.1 candidate is distinct from the previously submitted 0.6.0 binary.
