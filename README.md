# Moveventory

Native, offline-first Android moving inventory app. The development priority is an accurate Smart Box Finder and private, printable QR labels. This is a development build, with release blockers recorded in `deliverables/reports/RELEASE_READINESS.md`.

## Run

Install JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` or create an untracked `local.properties` containing `sdk.dir=C:/path/to/Android/Sdk`. Gradle 8.13 is bootstrapped by the committed wrapper.

```powershell
./gradlew.bat :app:assembleDebug
./gradlew.bat :app:installDebug
```

Debug package: `com.moveventory.app.debug`. Production package: `com.moveventory.app`. Core inventory, search, QR generation and document generation require no account or network configuration. New installations start empty. Fictional sample data is created only by automated tests, which restore prior records afterward.

## Verify

```powershell
python tools/localization.py --validate
./gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease
$env:ANDROID_SERIAL = 'your-test-device-id'
./gradlew.bat :app:connectedDebugAndroidTest
```

`tools/verify.ps1 -Serial <device>` combines these checks. Instrumentation tests exercise actual Room databases, full/partial transfers, FTS search, backup encryption, persistent reopening, QR generation, Android PDF rendering and Compose journeys. Tests write label samples and real screen captures into the debug app’s external files directory. See the validation reports for tests actually executed here.

For independent PDF inspection, install `requirements-dev.txt` into a development Python environment, then run `python tools/inspect_pdfs.py <pulled-validation-folder>`. This renders and checks PDFs created by the Android app; it does not substitute desktop-generated samples.

## Finder & labels

Search item names, descriptions, tags, categories, box codes/names, rooms, status identifiers and last recorded locations. Search supports accent folding and partial words through an encoded n-gram FTS index. Results distinguish identical belongings in different boxes. Filters and searches can be saved locally. Moving contents updates both box indexes transactionally.

Open a box to review contents, transfer quantities, update status/location, inspect history or open Print studio. QR payloads encode only a versioned random box identifier. Another device needs a restored copy of the database to resolve a label. Unknown or unsupported QR payloads never open links.

Print studio offers A4, US Letter, individual and custom layouts, partial-sheet offsets, PNG exports, PDF batches, private contents opt-in and Android printing with PDF fallback. Labels use error correction M, a four-module quiet zone and high-contrast QR modules. Use actual-size printing and test stock alignment. Commercial adhesive products and physical printing require independent validation.

## Privacy, language & voice

Records remain in private Android storage, with automatic Android backups disabled. Password-encrypted local backups preserve IDs and are validated before a confirmed transactional replacement. The database itself is not separately encrypted. No app INTERNET permission, analytics or remote AI is configured.

English plus agent-drafted French, Spanish, German and Arabic resources are included. The validator reports effective key coverage, regional fallbacks and outstanding locales. Human linguistic review remains outstanding. Arabic uses RTL layout. Users can select the language or use device defaults; unsupported device languages fall back to English.

Voice provides push-to-talk search transcription for review and optional user-initiated box readout. Android speech/TTS availability depends on the device, engine and locale. The device speech service may use the internet; permission and privacy explanations precede microphone use. Text and touch remain available. Expanded voice command actions are not implemented.

## Commercial configuration & release

Pricing, SKU and Premium limits remain proposals. This development build does not sell or simulate entitlements. Amazon purchasing, receipt verification, restore tests and approved commercial configuration are still required. Release builds are unsigned. Keep signing keys outside this repository; use a user-owned key before any installation or submission of a release artifact.

The Amazon Appstore no longer distributes to non-Amazon Android devices. Fire tablet testing is recorded by exact model and API, with untested configurations explicitly separated. No store submission, account changes, production service provisioning or publication is performed by the build scripts.

See `docs/ARCHITECTURE.md`, `docs/IMPLEMENTATION_PLAN.md`, `docs/ASSET_PROMPTS.md`, `.env.example` and `deliverables/` for architecture, artwork provenance, optional development translation configuration and evidence.
