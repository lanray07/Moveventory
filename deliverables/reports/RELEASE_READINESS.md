# Moveventory release-readiness report

Date: 6 December 2026. Version 0.3.0. Status: **release blocked**. The master brief is not complete; MASTER_BRIEF_COVERAGE.md separates implemented workflows from remaining engineering and review.

## Implemented milestone

Smart Box Finder and private printable UUID QR labels remain the priority. This milestone adds persistent project/room/box/item/task/quote/expense/contact/member/document/storage planning details, room checklists, structure duplication, scoped deletion, strict compatible item merges, unboxing, whole-box unpacking, guarded quotation editing, recorded-data insights, 16 optional moving-date templates, configurable private reminders and 24-hour snooze.

Camera/gallery review, rotation and centre crop are implemented before encrypted JPEG storage. Document metadata search, rename/replace/export and typed links preserve record identity; replaced viewer tokens are revoked. Actual camera/gallery/provider journeys still need device validation. Reviewed voice transcripts offer search/add-belonging/selected-status actions with confirmation; successful speech/TTS services and free-form interpretation remain unverified or incomplete. Purchases are explicitly unavailable.

Room schema 3 migrations and encrypted backups preserve optional planning metadata. Regression fixes use explicit logical editor field order across Android runtimes and preserve checklist completion when a property link is removed. The Finder journey scrolls to contents on portrait devices before asserting them.

## Verification

The final local build compiled debug, instrumentation and unsigned release APKs with JDK 17. **39 JVM tests passed**, with zero failures/errors/skips. **Five Python localization-validator regressions passed**. Android lint reports **zero errors and 151 warnings**, including zero MissingQuantity warnings; warning cleanup remains work. The final resource rebuild completed in 1m 28s after the preceding source build. Logs and unit XML are included.

Both final native suites reported **OK (51 tests)** with zero failures: Fire API 28 in 441.381 seconds and owned AOSP API 36 in 388.899 seconds. These are declared-case counts; physical Fire credential confirmation is conditionally skipped, while the emulator completes the real system credential flow. Both devices verify generic private notification posting and 24-hour snooze. The temporary emulator PIN was cleared after verification and the owned AVD stopped.

Android label fixtures contain 20 decodable QR instances across 11 pages and four layouts. The report fixture contains 80 distinct rows over six pages. Independent PyMuPDF inspection checks page/text bounds, completeness and default private-field exclusions; rendered contact sheets cover every page. Poppler also rendered all 17 Fire label/report pages for a separate visual check. This evidence does not certify physical stock, printers or optical scans.

A separate 1,000-box/10,000-belonging fixture records correctness, rebuild duration and ten query timings per device. Read the benchmark JSON for measured values; these configurations do not establish a universal performance or capacity guarantee.

## Localization and screenshot handover

**528/528 interface keys**, exact placeholders and four plural resources with required quantities cover 22 variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Device detection, manual selection, English fallback, local digits/Indian grouping, ISO date/time storage and Arabic RTL are implemented. Regional terminology and sampled Japanese/Hindi corrections are reproducible editorial overrides. All human_reviewed flags remain false; technical coverage is not language approval.

Nine real scenes per variant produce 198 worldwide captures per configuration, plus 15 focused images. The Fire pack contains 198 native screenshots, 22 listing drafts and original 114/512-pixel icons. The separate premium pack contains 198 compositions with native-rendered localized headlines, source capture/APK/test-APK hashes and crop bounds. Only system chrome is cropped; untouched app-only alternatives are retained. Use docs/SCREENSHOT_SUBMISSION_GUIDE.md when filling forms. Assets and copy remain candidates requiring language, visual and account-specific review; nothing has been uploaded or submitted.

## Release gates

- Finish remaining detailed assistant, household/loose-storage and broader workflow acceptance cases in the coverage matrix.
- Implement Amazon purchasing, server receipt verification, entitlement persistence and restore; approve SKU/offer and run purchase/error/refund sandbox tests. SDK/backend engineering is still required, beyond supplying credentials.
- Verify physical printing/adhesive alignment/optical scans, camera/gallery/document-provider journeys, supported speech/TTS engines and background reminder/battery behavior.
- Complete native-language, regional, accessibility/assistive-technology, security/privacy/dependency and broader Fire-model reviews. Resolve lint debt as appropriate.
- Complete privacy/support information, final promotional copy, trademark/demand checks and current account-specific store requirements.
- Configure an owner-held signing key, independently verify a signed release and obtain store-submission authorization.

No INTERNET permission, remote AI or analytics is configured. Room metadata/preferences are not separately encrypted. Cloud/device-transfer backup domains are excluded in configuration, but actual OEM transfer is untested. Notifications use generic private copy and approximate scheduling. External viewers, exports and printed copies have separate privacy implications. Production signing, purchases and store approval have not been tested; do not submit this build as production-ready.

## Clean CI

[GitHub Actions run 47661811204](https://github.com/lanray07/Moveventory/actions/runs/47661811204) passed for source commit `6b55aafe56eaca904cec225e47a2af2521c915bf`. It validated localization and Python regressions, ran JVM tests/lint and compiled debug, instrumentation and unsigned release APKs on a clean Linux runner. Subsequent evidence-only commits do not change application source.
