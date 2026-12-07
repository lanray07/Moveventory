# Release instructions

This repository is not approved for submission. Work through the release-readiness matrix before submission or publishing. A dedicated owner-authorized production key and signed 0.5.0 candidate were verified on 7 December 2026; this does not clear the remaining release gates.

1. Finish the missing product modules and regression tests; resolve all release-blocking defects. Check every mandatory master-brief criterion against evidence.
2. Approve the brand after independent trademark/marketplace review. Validate demand and the proposed one-time Premium offer. Approve SKU, price, entitlements and free limits.
3. Configure the current Amazon Appstore SDK, production receipt verification, entitlement persistence and restore. Test real sandbox product details, cancellation, failure, duplicate callbacks and restored purchases. Existing records must remain accessible after entitlement loss.
4. Review all 22 implemented interface variants and regional terminology. Run `tools/localization.py --validate`; obtain native-speaker review, long-text and RTL checks. Review Android printing/scanning library strings as well as app strings. Approve listing locales separately from interface locales and distribution countries.
5. Test the actual intended Fire OS models and orientations. Confirm camera access, QR optical scans offline, denials, damage/unknown payload recovery, speech/TTS engine-language capabilities and non-voice alternatives. Physically print at actual size on each supported paper/stock/printer combination and scan every output type.
6. Complete privacy documentation with real developer support/contact information and a proper assessment. Review local encryption, backup validation, secure document/photo attachments, deletion, accessibility, performance, monitoring and dependency licenses. No legal compliance claim is made by the app.
7. Preserve the dedicated Moveventory production signing identity outside GitHub. See SIGNING_GUIDE.md and the public SIGNING_CERTIFICATE.json pin. The 0.5.0 signed candidate passed signature, fingerprint, alignment and payload verification. Packaging preserves it and independently verifies it. Make an independent encrypted backup of the private key and recovery material; the same-disk recovery copy is not disaster recovery. Future releases must use this same key. Never put passwords or keys in GitHub or chat.
8. Review the nine native and premium composed screenshot candidates and draft listing for each of 22 variants. Follow SCREENSHOT_SUBMISSION_GUIDE.md when filling forms; use the matching locale/device set and native-only alternatives where required. Validate current Amazon image, metadata, ratings, privacy and binary requirements in the intended account. Raw validation screenshots are evidence, not approved submission assets.
9. Obtain explicit authorization for the production submission. Upload only a verified signed artifact with approved metadata. No script in this repository submits or publishes the app.

The unsigned release artifact is a build output for verification; it is not installable as an approved production application. GitHub CI runs compile/lint/unit checks and stores temporary artifacts. Physical-device, purchase and print tests remain separate.

## Local device verification

Before running tools/run-device-tests.ps1, let the device finish booting and verify a responsive, unlocked screen without system error dialogs. On an owned QA emulator, confirm window policy reports mIsShowing=false before and after setting a temporary test PIN; run an actual Compose form preflight before the full suite. A locked device can let database tests pass while preventing every activity test from resuming. DevicePin is restricted to ranchu emulators; never inject credentials into a personal device.

Preserve failed logs separately, compare APK hashes before and after testing, and accept captures only from a successful full run of that build. Remove temporary QA credentials and stop the owned emulator after verification. A passing settled run does not certify cold-start behavior under load; retain startup ANR evidence for the broader device review.
