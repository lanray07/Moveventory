# Release instructions

This repository is not approved for submission. Work through the release-readiness matrix before signing or publishing.

1. Finish the missing product modules and regression tests; resolve all release-blocking defects. Check every mandatory master-brief criterion against evidence.
2. Approve the brand after independent trademark/marketplace review. Validate demand and the proposed one-time Premium offer. Approve SKU, price, entitlements and free limits.
3. Configure the current Amazon Appstore SDK, production receipt verification, entitlement persistence and restore. Test real sandbox product details, cancellation, failure, duplicate callbacks and restored purchases. Existing records must remain accessible after entitlement loss.
4. Finish all requested interface locales and regional terminology. Run `tools/localization.py --validate`; obtain native-speaker review, long-text and RTL checks. Review Android printing/scanning library strings as well as app strings. Approve listing locales separately from interface locales and distribution countries.
5. Test the actual intended Fire OS models and orientations. Confirm camera access, QR optical scans offline, denials, damage/unknown payload recovery, speech/TTS engine-language capabilities and non-voice alternatives. Physically print at actual size on each supported paper/stock/printer combination and scan every output type.
6. Complete privacy documentation with real developer support/contact information and a proper assessment. Review local encryption, backup validation, secure document/photo attachments, deletion, accessibility, performance, monitoring and dependency licenses. No legal compliance claim is made by the app.
7. Prepare a user-owned production signing key outside this repository. Build with JDK 17 and the committed Gradle wrapper. Configure signing through private environment/local settings, never checked-in passwords. Sign and independently verify the APK using Android `apksigner`. Preserve the key for updates.
8. Generate the required eight actual localized app screenshot compositions per approved listing locale. Validate current Amazon image, metadata, ratings, privacy and binary requirements in the intended account. Raw validation screenshots are evidence, not approved submission assets.
9. Obtain explicit authorization for the production submission. Upload only a verified signed artifact with approved metadata. No script in this repository submits or publishes the app.

The unsigned release artifact is a build output for verification; it is not installable as an approved production application. GitHub CI runs compile/lint/unit checks and stores temporary artifacts. Physical-device, purchase and print tests remain separate.
