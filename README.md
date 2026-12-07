# Moveventory

Native, offline-first Android moving inventory app. The development priority is an accurate Smart Box Finder and private, printable QR labels. This is a development build, with release blockers recorded in `deliverables/reports/RELEASE_READINESS.md`.

[Privacy notice](PRIVACY.md) · [Support and general questions](https://github.com/lanray07/Moveventory/issues). GitHub issues are public; do not post household data or backup files.

## Run

Install JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` or create an untracked `local.properties` containing `sdk.dir=C:/path/to/Android/Sdk`. Gradle 8.13 is bootstrapped by the committed wrapper.

```powershell
./gradlew.bat :app:assembleDebug
./gradlew.bat :app:installDebug
```

Debug package: `com.moveventory.app.debug`. Production package: `com.moveventory.app`. Core inventory, search, QR generation and document generation require no account or network configuration. New installations start empty. Fictional sample data is created only by automated tests, which restore prior records afterward.

The 0.6.1 follow-up fixes receipt-specific cancellation after a repurchase. Purchase/refund and physical-print test scopes are documented in [PURCHASE_PRINT_QA.md](docs/PURCHASE_PRINT_QA.md); the signed 0.6.1 replacement is Submitted to Amazon as version code 7, pending review. See [submission evidence](deliverables/validation/amazon-production-submission-0.6.1.json).

## Verify

```powershell
python tools/localization.py --validate
python tools/validate_store_copy.py
python -m unittest discover -s tools -p "test_*.py"
node --test server/test/*.test.mjs
./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
$env:ANDROID_SERIAL = 'your-test-device-id'
./gradlew.bat :app:connectedDebugAndroidTest
```

`tools/verify.ps1 -Serial <device>` combines these checks. Instrumentation tests exercise actual Room databases, full/partial transfers, FTS search, backup encryption, persistent reopening, QR generation, Android PDF rendering and Compose journeys. Tests write label samples and real screen captures into the debug app’s external files directory. See the validation reports for tests actually executed here.

For independent PDF inspection, install `requirements-dev.txt` into a development Python environment, then run `python tools/inspect_pdfs.py <pulled-validation-folder>`. This renders and checks PDFs created by the Android app; it does not substitute desktop-generated samples.

## Finder & labels

Search item names, descriptions, tags, categories, box codes/names, rooms, status identifiers and last recorded locations. Search supports accent folding and partial words through an encoded n-gram FTS index. Results distinguish identical belongings in different boxes. Filters and searches can be saved locally. Moving contents updates both box indexes transactionally.

Open a box to review contents, transfer quantities, update status/location, inspect history or open Print studio. QR payloads encode only a versioned random box identifier. Another device needs a restored copy of the database to resolve a label. Unknown or unsupported QR payloads never open links.

Print studio offers A4, US Letter, individual and custom layouts, partial-sheet offsets, PNG exports, PDF batches, private contents opt-in and Android printing with PDF fallback. Labels use error correction M, a four-module quiet zone and high-contrast QR modules. Normal-detector preflight selects an alternative standard mask when the default symbol cannot be read at the tested scales; box IDs remain stable. Use actual-size printing and test stock alignment. Commercial adhesive products and physical printing require independent validation.

## Privacy, language & voice

Records remain in private Android storage, with automatic Android backups disabled. Password-encrypted local backups preserve IDs and are validated before a confirmed transactional replacement. The database itself is not separately encrypted. INTERNET permission supports Amazon billing and HTTPS receipt verification; household records are not sent to the verifier. No analytics or remote AI is configured. See PRIVACY.md for billing data and device-service disclosures.

579 interface strings and required plural quantities cover 22 locale variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Translations are drafts awaiting native-language review. Arabic uses RTL layout. Users can select a language or use device defaults; unsupported languages fall back to English. Numeric fields accept local digits and separators; financial validation respects currency precision.

Offline translation regeneration is optional: install `requirements-localization.txt`, run `python tools/prepare_translation_model.py`, then `python tools/translate_local.py`. The pinned development model processes public interface copy only. Model weights stay in ignored `tmp/` and are not bundled in the APK. No translation credentials or paid provider are required. Regional adaptation and grammar still need review.

## Moving operations

More → Moving operations contains trips, expected-box reconciliation, storage, properties, household members, removal contacts, loose items, quotation payments/refunds, and encrypted attachments. Loading and delivery are confirmed per box; recording a trip arrival does not mark its boxes delivered. Payment totals include net quotation payments once, alongside actual expenses; users must avoid also recording the same payment as an expense.

Box details include unpacked quantities, condition/value metadata, item handling flags, storage placement, and photo/document import. PDF/JPEG/PNG/WebP attachments have a 5 MB per-file limit, are encrypted with Android Keystore, and open through temporary read grants. Password backups decrypt attachment envelopes within the encrypted backup and re-encrypt them under the receiving device's key. Optional device-credential locking requires an existing secure device screen lock.

Tasks support household assignments, notes, fixed dates, moving-date offsets, and opt-in approximate reminders with configurable quiet hours (22:00–08:00 by default) and 24-hour snooze. Device notification permission/settings and battery policies affect delivery. Notifications contain generic copy rather than household task details.

The thirteen report categories export to PDF, CSV, or text through Android's document/share UI. Notes, addresses, values, member names and contacts are optional and excluded by default. Exports require confirmation and are not encrypted. CSV cells receive spreadsheet-formula protection. Inventory CSV interchange is also available.

Voice provides push-to-talk search transcription for review and optional user-initiated box readout. Android speech/TTS availability depends on the device, engine and locale. The device speech service may use the internet; permission and privacy explanations precede microphone use. Text and touch remain available. Reviewed transcripts can be used for search, adding a belonging or changing the selected box status after confirmation. Local command keywords can propose search, add-belonging quantities and recorded status changes for an exact active-project box code. Suggestions remain editable and require confirmation; unknown or ambiguous commands stay as raw text. Quantities use decimal digits. Local planning tools also accept typed commands without a speech engine. Broader free-form interpretation remains incomplete.

## Commercial configuration & release

The owner approved £7.99 once for lifetime Premium, SKU `moveventory_premium_lifetime`, with a free download, one active project and 20 boxes. Basic Finder/voice, label previews, existing records, inventory CSV and encrypted backup remain accessible. Premium adds unlimited projects/boxes, advanced Finder, QR scanning, label export/printing, insights and professional reports. The price shown to users comes from Amazon's localized product response. See [billing configuration](docs/PREMIUM_BILLING.md) and [approved offer](docs/PREMIUM_OFFER.json).

Version 0.6.0 implements Appstore SDK purchasing, restore, server receipt verification and encrypted signed offline leases. A complete App Tester/live RVS Cloud Sandbox purchase/restore/outage test passed on the owned Fire QA device. This does not verify production billing. The production HTTPS verifier is deployed on Cloudflare Workers with protected server credentials; signed inactive production responses are verified. A real charged production purchase remains untested at the owner's request. Do not submit the older signed 0.5.0 APK as the Premium build.

Cloudflare Worker hosting is prepared with pinned tools, an edge rate-limit binding and an actual workerd smoke test using disposable keys and intercepted RVS traffic. The owner approved a free commercial host after Vercel Hobby was confirmed ineligible. The eligible Free plan and protected production configuration were confirmed during deployment; no paid upgrade is authorized. See server/README.md for deployment boundaries.

Owner signing is wired through the four `MOVEVENTORY_SIGNING_*` variables in `.env.example`. Gradle reads process environment variables; it does not automatically load that file. All four must be supplied together, with the keystore kept outside the checkout. With none configured, release output remains unsigned. A dedicated owner key signed 0.5.0 previously; only its public certificate is tracked. Preserve that signing identity for updates. For future signing, retain the verified public billing URL/key, run `:app:validateProductionBilling`, and verify the deployed service and store flows.

The Fire candidate asset pack is generated with `python tools/package_store_assets.py` after device captures exist. It contains nine native screens per locale, candidate listing copy, and 114/512 px store icon variants. Native-language review, final commercial approval and account-specific submission checks remain required; the script never uploads anything.

Premium composed screenshot candidates are generated with `python tools/package_premium_screenshots.py`. Use `docs/SCREENSHOT_SUBMISSION_GUIDE.md` when filling submission forms: select the matching locale/device set and review every image. Both packs preserve genuine localized app UI; no submission or upload is automated.

Project and record planning details persist in Room schema 4, with migration and encrypted-backup coverage. Room checklists, box measurements/priority, item units/merge/unboxing, quote service details, document metadata/expiry and category insights are available. Camera/gallery photo review supports rotation and centre crop before encrypted storage; actual camera and external provider journeys still require device validation.

The Amazon Appstore no longer distributes to non-Amazon Android devices. Fire tablet testing is recorded by exact model and API, with untested configurations explicitly separated. No store submission, account changes, production service provisioning or publication is performed by the build scripts.

See `docs/ARCHITECTURE.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/ASSET_PROMPTS.md`, `.env.example` and `deliverables/` for architecture, artwork provenance, optional development translation configuration and evidence.

Local planning tools summarize recorded progress, flag possible duplicate names, suggest room order from user priorities, and provide editable supply lists and moving-quote enquiries. Supply tasks are added only after review. The unpacking overview separates partial progress, remaining quantities and completed rooms. Household members can have multiple assigned rooms. Loose belongings retain structured metadata through unboxing/reboxing and support confirmed storage arrival, search and retrieval. No live tracking or external AI is implied.

Prepare draft Amazon field packets with `python tools/prepare_submission.py` after verified current-build Fire captures and packaging. The tool checks metadata limits and image/build hashes, and never changes an account. See `docs/SUBMISSION_WORKSHEET.md` for live-entry status and unresolved owner fields.
