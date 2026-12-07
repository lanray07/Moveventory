# Moveventory release-readiness report

Date: 7 December 2026. Version 0.6.0. Status: **release blocked on production billing configuration and remaining external checks**. The master brief remains incomplete; MASTER_BRIEF_COVERAGE.md records the detailed boundaries.

## Current Premium milestone

The owner approved £7.99 lifetime Premium, Free download, one free active project and 20 boxes. Amazon's entitlement draft uses moveventory_premium_lifetime, ten saved localized descriptions and marketplace-converted prices. No IAP or app has been submitted. The owner authorized submission after billing is finished and confirmed the export declaration.

Appstore SDK 3.0.9 purchase, paginated restore, server RVS verification, signed account/receipt-bound leases and encrypted offline caching are implemented. Free limits apply to new creation and reactivation; existing records remain accessible. Advanced Finder, scanning, label export/printing, insights and professional reports require Premium. Basic inventory CSV and encrypted backup remain free. All 579 interface keys validate across 22 variants with exact placeholders. Listing drafts now disclose free limits and optional Premium.

Local checks pass: 63 JVM, 23 Python and ten Node server tests; debug/instrumentation/unsigned release builds; lint with zero errors and 254 warnings; four signing smoke scenarios using disposable keys. The unconfigured production-billing gate correctly refuses a production candidate. A full App Tester/live RVS Cloud Sandbox purchase/restore/outage/recovery test passed on KFTRWI/API 28 in 5.61 seconds. A discovered stale-cache race was fixed and the full purchase test passed afterward. See validation/billing-sandbox-result.json. This is not a real payment or production billing verification.

The QA device's original App Tester user, product fixture (hash verified), empty sandbox-mode flag and tunnel state were restored; the disposable local verifier was stopped. No other apps' transactions were reset. The current-build Fire suite passes all 68 declared cases with zero failures in 504.577 seconds; the separately configured App Tester and emulator credential cases are conditionally skipped in this ordinary run. It exports 198 worldwide scenes, 22 Premium-dialog captures and 19 focused images. Its explicit test entitlement fixture is not purchase evidence.

The new dialog checks exposed an actual localization defect: Android's dialog context could revert strings to English despite a selected app language. App-owned resource context now preserves the selected strings, plurals and number locale across dialog roots. The isolated Spanish regression and full 22-locale dialog run pass; Arabic RTL and localized quota digits were visually checked. Native-language approval remains outstanding.

The owner approved a free commercial-eligible host after Vercel Hobby was confirmed ineligible. Supabase's two free active projects are already in use and were left unchanged. A Cloudflare Worker now compiles and passes a real workerd smoke test with disposable keys/intercepted RVS traffic; ten Node tests pass. The required redirect-rejection compatibility flag and edge rate-limit binding are explicit. The existing Wrangler token authenticates but cannot read billing; owner sign-in is needed to confirm Workers Free before deployment. No paid upgrade, production secret upload or production deployment has occurred.

Clean [GitHub Actions run 47791451103](https://github.com/lanray07/Moveventory/actions/runs/47791451103) passes for source commit 8783a259ac957d2f3a92096a092d83a173f2279d. It checks 63 JVM, 23 Python and ten Node tests, the actual Cloudflare runtime, Android lint/builds and four disposable-key signing scenarios. The 68-case physical Fire run remains separate device evidence. Updated evidence/capture handover commits do not alter application source.

The live privacy questionnaire now includes User IDs and Device or other ID, collected for App functionality; both changes were reopened after reload and matched. Remaining older binary, descriptions, reviewer notes and galleries need replacement with current verified release materials. The saved signed 0.5.0 binary has no billing and must not be submitted as this milestone.

Cloudflare Workers Free plan confirmation, protected RVS secret/server signing key, live edge rate-limit and log-retention review, deployment/LAT/refund/account-switch checks and an owner-signed 0.6.0 remain open. Native-language approval, physical printing/scanning, supported speech engines, camera/provider and broader Fire/accessibility/security checks remain external gates. INTERNET now supports billing; the older no-network statements below describe 0.5.0 only.

## Historical 0.5.0 evidence

The following records describe the preceding signed version and earlier test runs. Current 0.6.0 facts above take precedence.

## Implemented milestone

Explicit localized command keywords now propose contents searches, adding a digit-based quantity and item name, or updating the recorded status of an exact active-project box code. The local assistant provides typed entry without a speech engine. Original input and editable proposed fields are shown before Save; Cancel leaves records unchanged. Unknown commands, malformed quantities and ambiguous codes/statuses do not select mutations. Existing movement validation remains authoritative. This is a bounded local grammar, not broad free-form understanding; spelled-out quantities are not interpreted.

Japanese, Korean and both Chinese variants now distinguish packing/packed and unpacking/completed states. Loading refers to boxes being loaded, rather than battery charging; selected Hindi status wording and German register were corrected. Every variant has 14 distinct displayed workflow statuses. Finder handling/relevance/offline wording and printable warnings also received explicit edits; command review has a generic typed/spoken title and places proposed fields before long help. Contents-search and QR screenshot headlines describe the actual feature and avoid implying that visible labels disclose no information. Canadian French, Latin American Spanish and Portuguese regional wording received selected overrides.

Smart Box Finder, transactional inventory/storage/household/unpacking workflows, encrypted attachments/backups, reports and private UUID QR payloads are retained. Room remains schema 4. QR generation still preflights normal detection at three scales and tries alternative standard masks when needed; retained-UUID and seeded regression coverage remains in place.

A public development privacy notice, project website and support tracker are hosted on GitHub. All three URLs were checked without authentication and returned HTTP 200. Support issues are public; private household records must not be posted there. The privacy notice describes current behavior and does not certify legal compliance.

## Verification

The final local check compiled debug, instrumentation and unsigned release APKs with JDK 17. **57 JVM tests passed** and **14 Python regressions passed**. Android lint reports **zero errors and 155 warnings**, including zero MissingQuantity warnings. The final copy build completed in 6m 51s. All three APK variants compile; that earlier release output was unsigned. A dedicated signed candidate is now verified; see the signing update below.

Three targeted command/resource checks passed on Fire in 20.039 seconds and on the owned API 36 emulator in 35.451 seconds. They cover the displayed commands in all 22 variants, actual typed entry, editable proposal fields, cancellation, explicit saving and named-box status changes. The earlier capture-helper failures are retained as diagnostic history: a Compose Dialog owns focus, so dialog captures check the active app root while ordinary locale captures retain Activity focus checks. The mutation assertions were retained.

The final Fire suite completed 65 declared cases in 475.809 seconds, with zero failures and the credential case conditionally skipped. The owned API 36 emulator passed all 65 in 493.977 seconds, including positive system credential confirmation. Both exported 217 native captures: 198 worldwide scenes and 19 focused images. Final source/APK hashes are in validation/verified-build.json. The temporary QA PIN was removed and the owned emulator stopped.

Digital label fixtures cover 20 QR instances over 11 pages/four layouts, including the retained detector failure UUID. Report fixtures contain 80 distinct rows over six pages. Independent PDF inspections check bounds/completeness/default private-field exclusions. Physical printing, adhesive alignment, optical scans, supported speech engines, camera/provider journeys and broader device/cold-start behavior remain separate checks.

## Localization and screenshot handover

**558/558 interface keys**, exact placeholders and four plural resources cover 22 variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Technical coverage and distinct status labels do not certify fluency. All human_reviewed flags remain false; native-language, regional, long-text and accessibility review are still required.

Nine actual app scenes per variant produce 198 worldwide captures per configuration, plus 19 focused images. The two new command-review images are typed-input evidence, not evidence of a successful speech engine. The Fire pack and separate 198-image premium pack preserve localized app UI with source/APK/test-APK hashes and crop metadata. Follow docs/SCREENSHOT_SUBMISSION_GUIDE.md for matching locale/device assets.

## Submission forms

The Amazon draft was saved using the owner-supplied public support email and GitHub support/privacy URLs. Thirteen description locales and nine tablet asset locales (81 premium screenshots, two icons per gallery) were entered and reread after a page reload. All description fingerprints and gallery identifiers matched. Ten non-English title/description/keyword sets received editorial corrections before entry; native-language approval remains outstanding. See docs/SUBMISSION_WORKSHEET.md and deliverables/validation/amazon-console-draft.json for exact locale mappings and persistence evidence.

The owner approved adults-only (18+) targeting and Free download. All 13 rating questions are now Complete. The 39-row privacy questionnaire is Saved for review; each row was reopened and verified after fresh navigation. Account creation is No and data deletion is Yes, with a verified GitHub deletion-instructions URL. Local search history is explicitly disclosed. All-country distribution remains a default pending final review. The dedicated owner-signed 0.5.0 APK is now uploaded and persisted in the Amazon draft. Revised reviewer notes (1694 characters) and DRM No also persisted after reload. Amazon preselected 12 Fire tablet entries and zero TV/automotive entries; defaults are not physical compatibility certification. API exclusions and an absent Amazon DRM SDK warning remain visible. Export certification was cleared in the final form but reappeared checked after reload, so persistence is unreliable and owner review remains essential. The publication date is blank; nothing was submitted or published. The console persisted Business > Organizers & Assistants as the primary category; earlier Productivity selections were transient.

## Release gates

- Complete broader free-form commands/spelled-out quantities, financial/scope explanations and remaining acceptance cases. Fractional measured quantities, richer loose-item document associations and multi-cycle storage history remain limitations.
- Implement Amazon purchasing, receipt verification, entitlements and restore, then test approved SKU/offer and purchase/error/refund sandbox cases. This requires engineering beyond credentials.
- Verify physical printing/optical scans, camera/gallery/providers, compatible speech/TTS engines and background reminder/battery behavior on intended devices.
- Complete native-language/regional, accessibility, security/privacy/dependency and wider Fire-model/cold-start review. Resolve lint debt as appropriate.
- Complete owner support/contact and privacy-policy review, exact store declarations, trademark/demand checks and approved promotional copy.
- Preserve an independent backup of the verified signing identity, test the freshly signed candidate on devices, complete reviewed draft fields and obtain authorization before submission/publication.

No INTERNET permission, remote AI or analytics is configured. The Room database/preferences are not separately encrypted. External speech services, viewers, exports and printing have their own data implications. The signed candidate is cryptographically verified; the physical Fire signed-install/startup check passed, while purchases and store approval remain untested.

## Clean CI

[GitHub Actions run 47677787570](https://github.com/lanray07/Moveventory/actions/runs/47677787570) passed for final source commit `fa138936523dae604d75a01c01acfb83af458bf9`. It validates localization/status distinctness/editorial synchronization, runs 14 Python and 57 JVM regressions with lint, and builds debug, instrumentation and unsigned release APKs on a clean Linux runner. The subsequent store-copy/submission-packet update changes editorial data and offline packet provenance; application source and screenshot captures remain at that verified build.

Latest clean CI: [run 47700096535](https://github.com/lanray07/Moveventory/actions/runs/47700096535) succeeded for commit `788b6d0ed4ae150f3cfec39aafbe97478116a5ee`, including the corrected store packets and deletion/privacy documentation. Later console-audit updates change documentation/evidence only.

## Signed candidate update — 7 December 2026

Owner approved a dedicated Moveventory RSA-3072 production key with a 10000-day certificate. Private material is outside GitHub with restricted local access. The recovery copy matches, but no independent offline backup is confirmed. Public identity is pinned in docs/SIGNING_CERTIFICATE.json.

The signed 0.5.0 APK passes independent v2 signature/fingerprint and 16K zip-alignment checks. All 177 payload entries match the verified unsigned input. Delivery packaging independently verifies and preserves it. This is a signed candidate, not production-readiness certification. The Fire tablet reconnected: a fresh signed production-package install and startup check passed on KFTRWI/API 28, with a resumed activity, matching installed APK hash/certificate and no observed fatal/ANR lines. This is a startup check, not full release user journeys. The owned QA emulator stayed offline and was stopped; no signed-emulator result is claimed.

Current local checks: Gradle unit/lint/release build passed; 57 JVM tests, 23 Python regressions, zero lint errors and 155 warnings. Localization validates 558/558 keys in all 22 variants, with zero placeholder errors; store-copy validation passes. Four real signing/verification scenarios pass using disposable QA keys, which are deleted. CI now exercises that workflow without owner keys. See validation/production-signing.json and validation/signing-workflow-smoke.json.

The Linux signing check exposed a Build Tools 37 output change: its certificate label is V3.0 Signer:. The verifier now accepts legacy numbered labels, SDK-range labels and scheme prefixes while requiring one signer and the pinned certificate in every reported range. Regressions cover these formats, extra/different signers and debug certificates. The failure was reproduced using Google's official checksum-verified Linux Build Tools 37 JAR on local JDK 17; all four real signing scenarios and independent owner-APK verification then passed. Temporary SDK/QA material was removed. See validation/apksigner37-compatibility.json. Clean Linux CI [run 47773096694](https://github.com/lanray07/Moveventory/actions/runs/47773096694) passed for signing-tool commit `a85e9ffbe86edf64245a0e4fa425ad5521fa356a`, including localization, all 23 Python regressions, JVM/lint/APK builds and all four real disposable-key signing scenarios. The owner key was not used in CI. Subsequent handover changes contain documentation/evidence only.
