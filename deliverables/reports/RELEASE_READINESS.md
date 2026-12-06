# Moveventory release-readiness report

Date: 6 December 2026. Status: **release blocked**. Version 0.2.0 is a development milestone; the full master brief is not complete. See `MASTER_BRIEF_COVERAGE.md` for remaining engineering work.

## Implemented milestone

Smart Box Finder and private UUID QR labels are joined by expected/load/delivery trip reconciliation, storage placements, properties, household members, company contacts, loose inventory, quotation payments/refunds, unpacking quantities, item condition/value, encrypted document/photo attachments, thirteen report categories, approximate task reminders and optional device-credential lock. These features use persistent local records. Purchases remain explicitly unavailable.

Attachment work uncovered a Fire Keystore single-call encryption limit. Streaming encryption verifies the expected ciphertext length; native regressions cover 1 KiB, 64 KiB, 1 MiB and 5 MiB bodies, independent destination keys, backup restore and read-only attachment access. Bodies live in private encrypted files to avoid SQLite CursorWindow limits.

## Build verification

Debug APK, test APK and unsigned release APK compiled with JDK 17. JVM tests: **32, zero failures**. Android lint: **zero errors, 163 warnings**; no error-hiding baseline. The final build used nonincremental Kotlin compilation in-process with a 2 GiB Gradle heap while the emulator was present. Build logs and unit XML are included in `../android/build-logs` and `../validation/unit`.

Both final suites reported OK (32 tests), zero failures. Outcomes are recorded in the accompanying logs. Each suite declares 32 cases; physical Fire credential confirmation is skipped because that case requires a test-owned emulator credential. Android-generated labels contain 20 decodable QR instances over 11 pages. The report fixture contains 80 distinct rows over six pages; independent PDF inspection checks bounds and completeness.

## Localization and assets

**324/324 interface keys**, four plural resources and placeholder validation cover 22 variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Translations are machine drafts with selected terminology corrections; **native-language approval remains outstanding**. Regional variants can share base-language copy. Structural coverage is not linguistic approval. Lint still flags 24 MissingQuantity warnings in regional plural resources (including million-count forms); those grammatical cases require correction/review before release.

Eight real native scenes per variant are captured on each tested configuration. Fire listing candidates include 176 screenshots, 22 metadata/headline drafts and original 114/512-pixel square icons. Packaging checks enforce dimensions and metadata length limits. No Amazon acceptance or final commercial-copy approval is claimed.

## Release gates

- Complete detailed workflows in the master-brief coverage matrix.
- Implement and sandbox-test Amazon purchasing, server receipt verification, entitlements and restore; approve commercial terms and SKU.
- Test physical print alignment, adhesive stock and optical scans, full document-provider journeys, actual reminder delivery and supported speech/TTS engines.
- Obtain native-language, accessibility, larger-data performance, security/privacy and broader Fire-device reviews.
- Complete promotional assets, privacy/support information, trademark/demand checks and account-specific store requirements.
- Configure an owner-held production signing key, verify the signed release and obtain submission authorization.

The app has no INTERNET permission or configured remote AI/analytics. Room metadata is not separately encrypted. Reminders use approximate WorkManager scheduling with fixed quiet hours. External viewers and exported/printed copies have separate privacy implications. Production signing and purchases have not been tested. Do not submit this development build as production-ready.

## Clean CI confirmation

[GitHub Actions run 47643916457](https://github.com/lanray07/Moveventory/actions/runs/47643916457) passed for source commit `20397717a69882431b3ecd9c172aad64905b3ee4`. The clean Linux run validated localization, ran JVM tests/lint and compiled debug, instrumentation and unsigned release APKs. Subsequent delivery-only commits do not change the application source. The corrected worldwide capture test also passed separately on both devices (one complete 22-variant journey each).
