# Verification logs

final-build.log records the final local build; fire-tests.log and emulator-tests.log record the complete final native suites, including worldwide captures. Unit XML, lint, copy validation, device capability/benchmark JSON and PDF inspections are under deliverables/validation. release-checks.log records hashes and debug signature verification; release output remains unsigned.

household-regression-tests.log records six targeted storage, metadata, household, migration and EXIF tests before the final full suites. household-ui-tests.log records four real form journeys after the transactional snapshot fix. These targeted checks supplement the complete final evidence. validation/diagnostics/unpacking-regression-before-fix.log intentionally records the failing pre-fix legacy-status case; the matching final JVM case passes. It is diagnostic history, not a current release-test failure.

Localization logs distinguish technical resource coverage from 14 validator regressions. Copy checks detect known terminology/synchronization regressions and do not grant native-language approval. No log certifies physical printing, optical scans, successful speech engines, purchases or store approval.

The QR mask diagnostic logs retain two pre-fix JVM failures and the matching three passing tests after correction. They replay a normal-detector failure found in the API 36 PDF test; the final full suites must pass independently.

Version 0.5 command-fire-target-tests.log and command-emulator-target-tests.log each record three passing resource/actual typed-form checks. Earlier household logs and the QR/progress pre-fix diagnostics are retained from version 0.4 as history; the final 0.5 full suites independently cover those workflows. command-dialog-capture-before-fix.log records the corrected test-helper focus assumption, not a remaining application failure.
