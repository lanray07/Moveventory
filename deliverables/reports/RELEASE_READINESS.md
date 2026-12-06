# Moveventory release-readiness report

Date: 6 December 2026. Version 0.4.0. Status: **release blocked**. The master brief is not complete; MASTER_BRIEF_COVERAGE.md separates implemented workflows from remaining engineering and review.

## Implemented milestone

Smart Box Finder and private printable UUID QR labels remain the priority. This milestone completes structured loose-item metadata and unbox/rebox transfers, confirmed storage arrival/retrieval with search, multiple household room assignments, a priority unpacking overview, and local planning tools. The tools summarize recorded progress/unfinished tasks, flag possible duplicate names, suggest room order from user priorities, add reviewed supply tasks and generate editable moving-quote enquiries. They do not invent inventory or contact external AI.

Room schema 4 preserves existing data through the v1/v2/v3 migration chain. Optional new records are included in validated encrypted backups; old single-room assignments remain readable. Storage/room links are project-validated, arrival confirmations are idempotent, and stored loose items must be retrieved before reboxing. Metadata and quantities move transactionally.

Regression work fixed two progress defects: legacy UNPACKED statuses no longer hide outstanding item quantities, and the view model now publishes one transactional snapshot instead of mixing separate table streams. Insights and unpacking use the same progress calculation. Photo decoding applies all eight EXIF orientations where supported; JPEG metadata decoding and transform pixels are tested. Long user-requested readouts queue bounded text chunks without dropping characters or splitting surrogate pairs. Real camera/provider and supported speech-engine journeys remain separate checks.

A retained API 36 PDF failure exposed a scanner-hostile default QR mask. Generation now preflights normal detection at three scales and falls back to other standard masks without changing payloads or quiet zones. Three JVM regressions cover the retained UUID, 128 seeded UUIDs and cache isolation; the native PDF fixture always includes the retained UUID. The failing pre-fix replay is preserved as diagnostic history.

## Verification

The final local build compiled debug, instrumentation and unsigned release APKs with JDK 17. **49 JVM tests passed**, with zero failures/errors/skips. **Nine Python resource/copy-validation regressions passed**. Android lint reports **zero errors and 155 warnings**, including zero MissingQuantity warnings. Lint debt remains review work. The frozen final build completed in 6m 46s.

The final Fire suite completed 62 declared cases in 454.889 seconds, with zero failures and the system-credential case conditionally skipped. The owned API 36 emulator passed all 62 cases in 337.99 seconds, including positive system credential confirmation. Each successful run produced 215 native captures (198 worldwide scenes and 17 focused images). Final APK/source hashes are recorded in validation/verified-build.json. The temporary QA PIN was removed and the owned emulator stopped.

Cold-boot emulator startup/System UI ANRs and a failed attempt made behind keyguard are retained separately as diagnostics. After recovering the device, its normal launcher/unlocked state and an actual Compose form were checked before the final full run. This does not certify cold starts under load; broader device review remains outstanding.

Six targeted Fire regressions passed for new metadata/storage/household/migration/EXIF behavior. Four actual Fire form journeys passed after the transactional snapshot fix. The pre-fix legacy-status test failure is retained separately as diagnostic history; the matching final JVM case passes.

Android label fixtures contain 20 decodable QR instances across 11 pages and four layouts. The report fixture contains 80 distinct rows over six pages. Independent PyMuPDF inspection checks page/text bounds, completeness and default private-field exclusions; rendered contact sheets cover every page. Poppler also rendered all 17 Fire label/report pages for a separate visual check. This evidence does not certify physical stock, printers or optical scans.

A separate 1,000-box/10,000-belonging fixture records correctness, rebuild duration and ten query timings per device. Read the benchmark JSON for measured values; these configurations do not establish a universal performance or capacity guarantee.

## Localization and screenshot handover

**553/553 interface keys**, exact placeholders and four plural resources with required quantities cover 22 variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Device detection, manual selection, English fallback, local digits/Indian grouping, ISO date/time storage and Arabic RTL are implemented. All nine headlines per variant have explicit editorial overrides. Moving-quote/service terms, enquiry templates, selected workflow labels, confirmation text and branding are corrected at the resource source. Checks cover caption/resource synchronization and known citation-terminology regressions. All human_reviewed flags remain false; technical coverage is not language approval.

Nine real scenes per variant produce 198 worldwide captures per configuration, plus 17 focused images. The Fire pack contains 198 native screenshots, 22 listing drafts and original 114/512-pixel icons. The separate premium pack contains 198 compositions with native-rendered localized headlines, source capture/APK/test-APK hashes and crop bounds. Only system chrome is cropped; untouched app-only alternatives are retained. Use docs/SCREENSHOT_SUBMISSION_GUIDE.md when filling forms. Assets and copy remain candidates requiring language, visual and account-specific review; nothing has been uploaded or submitted.

## Release gates

- Complete remaining localized structured-intent/voice parsing, deeper financial explanations and broader workflow acceptance cases in the coverage matrix. Fractional quantities, richer loose-item document associations and multi-cycle storage history remain limitations.
- Implement Amazon purchasing, server receipt verification, entitlement persistence and restore; approve SKU/offer and run purchase/error/refund sandbox tests. SDK/backend engineering is still required, beyond supplying credentials.
- Verify physical printing/adhesive alignment/optical scans, camera/gallery/document-provider journeys, supported speech/TTS engines and background reminder/battery behavior.
- Complete native-language, regional, accessibility/assistive-technology, security/privacy/dependency and broader Fire-model reviews. Resolve lint debt as appropriate.
- Complete privacy/support information, final promotional copy, trademark/demand checks and current account-specific store requirements.
- Configure an owner-held signing key, independently verify a signed release and obtain store-submission authorization.

No INTERNET permission, remote AI or analytics is configured. Room metadata/preferences are not separately encrypted. Cloud/device-transfer backup domains are excluded in configuration, but actual OEM transfer is untested. Notifications use generic private copy and approximate scheduling. External viewers, exports and printed copies have separate privacy implications. Production signing, purchases and store approval have not been tested; do not submit this build as production-ready.

## Clean CI

[GitHub Actions run 47670264016](https://github.com/lanray07/Moveventory/actions/runs/47670264016) passed for source commit `62f595dd32f5777757fb02565151e37e6852e66c`. It validates localization and edited-copy synchronization, runs Python/JVM regressions and lint, and compiles debug, instrumentation and unsigned release APKs on a clean Linux runner. Later evidence-only commits preserve this application/tooling source.
