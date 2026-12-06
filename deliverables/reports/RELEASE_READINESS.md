# Moveventory release-readiness report

Date: 6 December 2026. Overall release status: **BLOCKED**. This is a functional development milestone focused on Smart Box Finder and printable QR labels, not a completed Amazon submission package.

## Delivered source and artifacts

- **PASS** — Native Kotlin / Compose / Room source at `D:\App Projects\Moveventory`.
- **PASS** — Debug APK: `deliverables/android/debug/Moveventory-debug.apk`, isolated package `com.moveventory.app.debug`.
- **PASS** — Unsigned release compilation: `deliverables/android/release/Moveventory-release-unsigned.apk`.
- **BLOCKED** — Production signing and submission: a user-owned signing key, final configuration and release approvals are not configured.
- **PASS** — Original vector/adaptive/monochrome launcher resources, 512/1024 PNG icon masters and generated onboarding artwork exist. Prompts and provenance are in `docs/ASSET_PROMPTS.md`.
- **NOT TESTED** — The complete requested promotional asset set and final eight screenshot compositions per approved listing locale are not complete.

## Builds and tests

Commands executed:

```powershell
./gradlew.bat clean :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:assembleRelease :app:lintDebug
./tools/run-device-tests.ps1 -Serial <test-device> -Label fire
python tools/localization.py --validate
python tools/inspect_pdfs.py deliverables/validation/fire/validation
```

- **PASS** — 21 JVM domain tests, zero failures.
- **PASS** — Fresh Linux [GitHub Actions run 47630112249](https://github.com/lanray07/Moveventory/actions/runs/47630112249) built and checked source commit `ea3c2a8` successfully. Subsequent handover-only changes do not alter application code.
- **PASS** — 17 instrumentation/Compose tests on Amazon `KFTRWI`, API 28, zero failures. Landscape captures are 1920 × 1200, density 240.
- **PASS** — Android lint: zero errors, 62 warnings. Warnings remain for follow-up; no lint baseline hides errors.
- **PASS** — 17 tests on the API 36 Android emulator in 1080 × 1920 / 420 dpi portrait layout, zero failures, with airplane mode enabled. Total: 55 passing checks across the JVM suite and both device configurations.
- **NOT TESTED** — Complete accessibility/screen-reader, performance, stress, crash recovery, rotation and all-device regression matrices.

The Fire run caught and fixed a real portability bug: explicit FTS `AND` returned no matches on its SQLite build. The populated index returned matches using whitespace intersection. A focused device regression now checks portable multi-word matching. PDF page dimensions now round to the nearest point and are checked against nominal millimetres with a 0.51-point tolerance.

## Functional validation

| Area | Status | Verified scope / limitation |
|---|---|---|
| Moving inventory | PASS | Relational storage, unique project box codes and global UUIDs, item creation, full/partial quantity transfers, transactional index updates, persistent database reopen. |
| Smart Box Finder | PASS | Actual UI finds coffee machine in KIT-007; partial/accent/Unicode matches, duplicate belongings in distinct boxes, empty unknown searches, updated associations after transfer. Search is scoped to the selected move. |
| QR generation and privacy | PASS | Versioned UUID-only payload, strict malformed/URL/version rejection, bitmap decoding and correct local-record associations. |
| Optical camera scanning | NOT TESTED | ZXing camera integration and manual fallback are implemented; no camera-to-physical-label scan was executed. |
| Printable labels | PASS | Android-generated A4, Letter, single and used-sheet PDFs; all 20 labels across 11 pages decoded after Android PDF rasterization. Standalone QR and label PNG decode too. |
| PDF inspection | PASS | Four PDFs have nominal page sizes, text within page bounds, private-summary sentinel excluded, and all pages rendered and visually inspected. |
| Physical printing | NOT TESTED | No actual printer, adhesive product, print-service write flow or physical QR readability test has been completed. |
| Movement history | PASS | Status/location history, explicit backward-status corrections, duplicate same-status suppression. |
| Full loading/delivery reconciliation | NOT TESTED | Multi-load/trip manifests, expected-versus-arrived reconciliation and completed-move reporting are not fully implemented. |
| Financial arithmetic | PASS | Decimal-safe 68% progress, £1,000 − £840 = £160, £650 − £150 − £500 = £0, £170 quotation difference, and separate GBP/EUR totals. |
| Financial user journeys | NOT TESTED | Expense/estimate and quotation record screens exist; payments, deposits, refunds, service comparison UI and full sandbox/user-journey validation remain incomplete. |
| Backup and restore engine | PASS | AES-GCM round-trip, wrong password/tamper rejection, IDs/history/search preserved, invalid restore leaves existing records intact. Export and import share a 30 MiB maximum. |
| Document-picker backup/export journey | NOT TESTED | Real Android document-picker integration exists; manual provider selection, replacement and cancellation paths need end-to-end tests. |
| Rooms/tasks/projects | NOT TESTED | Persistent forms, archive/switch and basic progress are implemented; full required CRUD/reminders/history journeys are not comprehensively UI-tested. |
| Voice fallback | PASS | On this Fire tablet no recognition service is available. The actual unavailable-service dialog and typed-search fallback pass. No microphone permission is requested when the service is absent. |
| Speech/TTS by language | NOT TESTED | Push-to-talk transcript review and opt-in user-initiated readout are implemented; successful speech recognition/readout on a supported engine/locale have not been verified. Expanded command actions are not implemented. |
| Local assistant | NOT TESTED | Editable room-based packing-task template is implemented; broader assistant capabilities and their tests remain incomplete. No external AI is connected. |
| Amazon purchasing | BLOCKED | No product is registered or connected; IAP, verification, entitlement and restore implementation/tests remain required. No purchases are simulated and no payments are taken. |

## Localization and screenshots

- **PASS** — 218 string keys per included family: English, French, Spanish, German and Arabic. Four plural resources per family; Arabic includes all six plural quantities. Placeholder and plural validation passes. Regional tags may share language resources; this is effective coverage, not separately adapted regional copy.
- **PASS** — Packaged translations and RTL configuration tested; actual finder and label UI captured in the four translated families with localized fictional fixture names.
- **NOT TESTED** — Native-speaker review, all grammatical/terminology cases, full long-text/accessibility coverage, scanner/print-service library text and worldwide localized input are not approved.
- **NOT TESTED** — The remaining requested languages have no complete resource sets. See `deliverables/localization/validation/coverage.json` for explicit missing keys.
- **BLOCKED** — Automated provider translations require optional development credentials; no provider request or charge has been made.
- **PASS** — Fire raw captures: five English screens and two each for fr-FR, es-ES, de-DE and Arabic, 13 files per device, 26 files total including the portrait emulator run. Paths are in `store-assets/screenshots/SCREENSHOT_MANIFEST.csv`.
- **NOT TESTED** — These raw validation captures are not approved Amazon screenshot compositions. Eight final compositions per approved listing locale, store metadata translations and marketplace limits remain outstanding.

## Privacy, compatibility and commercial limits

- **PASS** — Packaged application requests no INTERNET permission; camera and microphone are optional. Records are local, automatic app backup is disabled, and exported QR payloads contain no private inventory. Backup cryptography is exercised on device.
- **NOT TESTED** — A comprehensive security/dependency/privacy assessment and legal review have not been completed. Room itself is not separately encrypted. Secure photo/document attachments, app lock and full deletion/export UI verification remain incomplete.
- **PASS** — Exact Fire capability record is under `validation/fire/validation/device-capabilities.json`: camera hardware present, printing framework present, speech-recognition service absent. These are capability observations, not proof of optical scanning or physical printing.
- **NOT TESTED** — Other Fire models/OS versions, stock/printer combinations, full offline optical scanning and speech-language matrices.
- **BLOCKED** — Amazon distribution on non-Amazon Android devices ended in 2025; another distribution route would be required. No Fire TV application is claimed.
- **BLOCKED** — Brand/trademark clearance, demand, final price, SKU, Premium limits and Amazon account-specific submission requirements remain unverified. Proposed pricing and limits are not enforced as an approved offer.

## Work remaining before release

Complete the master-brief modules that are not implemented: secure attachments/photos, notifications and quiet hours, full storage/property/member models, expanded voice intents, full moving-day reconciliation, deposit/payment management, reports/CSV, approved Amazon billing, all requested locales, complete localized marketing assets and submission metadata. Current amount entry supports up to two decimal places; broader localized/currency-specific input needs work. Large inventory/print batch performance is not verified. Custom small labels can be rejected if text leaves insufficient QR space. Named commercial adhesive products are not certified.

Next validation priorities are physical print/scan trials on the intended Fire devices, a successful supported voice-engine run, complete core form and export/restore UI journeys, and native-language/accessibility review. Follow `docs/RELEASE_INSTRUCTIONS.md` before any signing or submission. Do not publish this development build as production-ready.
