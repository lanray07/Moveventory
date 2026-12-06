# Moveventory release-readiness report

Date: 6 December 2026. Version 0.5.0. Status: **release blocked**. The master brief remains incomplete; MASTER_BRIEF_COVERAGE.md records remaining engineering and external review.

## Implemented milestone

Explicit localized command keywords now propose contents searches, adding a digit-based quantity and item name, or updating the recorded status of an exact active-project box code. The local assistant provides typed entry without a speech engine. Original input and editable proposed fields are shown before Save; Cancel leaves records unchanged. Unknown commands, malformed quantities and ambiguous codes/statuses do not select mutations. Existing movement validation remains authoritative. This is a bounded local grammar, not broad free-form understanding; spelled-out quantities are not interpreted.

Japanese, Korean and both Chinese variants now distinguish packing/packed and unpacking/completed states. Loading refers to boxes being loaded, rather than battery charging; selected Hindi status wording and German register were corrected. Every variant has 14 distinct displayed workflow statuses. Finder handling/relevance/offline wording and printable warnings also received explicit edits; command review has a generic typed/spoken title and places proposed fields before long help. Contents-search and QR screenshot headlines describe the actual feature and avoid implying that visible labels disclose no information. Canadian French, Latin American Spanish and Portuguese regional wording received selected overrides.

Smart Box Finder, transactional inventory/storage/household/unpacking workflows, encrypted attachments/backups, reports and private UUID QR payloads are retained. Room remains schema 4. QR generation still preflights normal detection at three scales and tries alternative standard masks when needed; retained-UUID and seeded regression coverage remains in place.

A public development privacy notice, project website and support tracker are hosted on GitHub. All three URLs were checked without authentication and returned HTTP 200. Support issues are public; private household records must not be posted there. The privacy notice describes current behavior and does not certify legal compliance.

## Verification

The final local check compiled debug, instrumentation and unsigned release APKs with JDK 17. **57 JVM tests passed** and **14 Python regressions passed**. Android lint reports **zero errors and 155 warnings**, including zero MissingQuantity warnings. The final copy build completed in 6m 51s. All three APK variants compile; release output remains unsigned.

Three targeted command/resource checks passed on Fire in 20.039 seconds and on the owned API 36 emulator in 35.451 seconds. They cover the displayed commands in all 22 variants, actual typed entry, editable proposal fields, cancellation, explicit saving and named-box status changes. The earlier capture-helper failures are retained as diagnostic history: a Compose Dialog owns focus, so dialog captures check the active app root while ordinary locale captures retain Activity focus checks. The mutation assertions were retained.

The final Fire suite completed 65 declared cases in 475.809 seconds, with zero failures and the credential case conditionally skipped. The owned API 36 emulator passed all 65 in 493.977 seconds, including positive system credential confirmation. Both exported 217 native captures: 198 worldwide scenes and 19 focused images. Final source/APK hashes are in validation/verified-build.json. The temporary QA PIN was removed and the owned emulator stopped.

Digital label fixtures cover 20 QR instances over 11 pages/four layouts, including the retained detector failure UUID. Report fixtures contain 80 distinct rows over six pages. Independent PDF inspections check bounds/completeness/default private-field exclusions. Physical printing, adhesive alignment, optical scans, supported speech engines, camera/provider journeys and broader device/cold-start behavior remain separate checks.

## Localization and screenshot handover

**558/558 interface keys**, exact placeholders and four plural resources cover 22 variants: en-GB, en-US, en-AU, es-ES, es-419, fr-FR, fr-CA, de-DE, it-IT, pt-BR, pt-PT, nl-NL, pl-PL, sv-SE, ja-JP, hi-IN, ar, tr-TR, id-ID, ko-KR, zh-Hans and zh-Hant. Technical coverage and distinct status labels do not certify fluency. All human_reviewed flags remain false; native-language, regional, long-text and accessibility review are still required.

Nine actual app scenes per variant produce 198 worldwide captures per configuration, plus 19 focused images. The two new command-review images are typed-input evidence, not evidence of a successful speech engine. The Fire pack and separate 198-image premium pack preserve localized app UI with source/APK/test-APK hashes and crop metadata. Follow docs/SCREENSHOT_SUBMISSION_GUIDE.md for matching locale/device assets.

## Submission forms

The Amazon draft was saved using the owner-supplied public support email and GitHub support/privacy URLs. Thirteen description locales and nine tablet asset locales (81 premium screenshots, two icons per gallery) were entered and reread after a page reload. All description fingerprints and gallery identifiers matched. Ten non-English title/description/keyword sets received editorial corrections before entry; native-language approval remains outstanding. See docs/SUBMISSION_WORKSHEET.md and deliverables/validation/amazon-console-draft.json for exact locale mappings and persistence evidence.

The owner approved adults-only (18+) targeting and Free download. All 13 rating questions are now Complete. The 39-row privacy questionnaire is Saved for review; each row was reopened and verified after fresh navigation. Account creation is No and data deletion is Yes, with a verified GitHub deletion-instructions URL. Local search history is explicitly disclosed. All-country distribution remains a default pending final review. Owner signing, device selection, optional SKU review and export/import certification remain outstanding. Reviewer notes were entered but did not persist before binary upload; their source is preserved in docs/AMAZON_TESTING_INSTRUCTIONS.txt and repopulated in the open form. No production binary was uploaded and nothing submitted or published. The console persisted Business > Organizers & Assistants as the primary category; earlier Productivity selections were transient.

## Release gates

- Complete broader free-form commands/spelled-out quantities, financial/scope explanations and remaining acceptance cases. Fractional measured quantities, richer loose-item document associations and multi-cycle storage history remain limitations.
- Implement Amazon purchasing, receipt verification, entitlements and restore, then test approved SKU/offer and purchase/error/refund sandbox cases. This requires engineering beyond credentials.
- Verify physical printing/optical scans, camera/gallery/providers, compatible speech/TTS engines and background reminder/battery behavior on intended devices.
- Complete native-language/regional, accessibility, security/privacy/dependency and wider Fire-model/cold-start review. Resolve lint debt as appropriate.
- Complete owner support/contact and privacy-policy review, exact store declarations, trademark/demand checks and approved promotional copy.
- Configure and verify an owner-signed release. Complete reviewed draft fields and obtain authorization before final publication.

No INTERNET permission, remote AI or analytics is configured. The Room database/preferences are not separately encrypted. External speech services, viewers, exports and printing have their own data implications. The release remains unsigned and purchases/store approval have not been tested.

## Clean CI

[GitHub Actions run 47677787570](https://github.com/lanray07/Moveventory/actions/runs/47677787570) passed for final source commit `fa138936523dae604d75a01c01acfb83af458bf9`. It validates localization/status distinctness/editorial synchronization, runs 14 Python and 57 JVM regressions with lint, and builds debug, instrumentation and unsigned release APKs on a clean Linux runner. The subsequent store-copy/submission-packet update changes editorial data and offline packet provenance; application source and screenshot captures remain at that verified build.

Latest clean CI: [run 47700096535](https://github.com/lanray07/Moveventory/actions/runs/47700096535) succeeded for commit `788b6d0ed4ae150f3cfec39aafbe97478116a5ee`, including the corrected store packets and deletion/privacy documentation. Later console-audit updates change documentation/evidence only.
