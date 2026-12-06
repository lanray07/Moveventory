# Device compatibility evidence

Version 0.4.0 configurations:

| Configuration | Executed scope | Remaining checks |
|---|---|---|
| Amazon KFTRWI, API 28, 1920 × 1200 landscape, density 240 | Inventory, operations, planning, migrations, encrypted attachments, reports, UI, private notification/snooze and 22-locale capture journeys | Physical credentials, optical scans, real printing/camera/provider journeys and supported speech/TTS |
| Owned AOSP x86_64 emulator, API 36, 1080 × 1920 portrait, density 420, airplane mode enabled | Same declared suite plus system credential confirmation using an isolated temporary PIN | Real camera/printer/speech hardware and broader device behavior |

The suites declare 62 cases each; final outcomes are in ../android/build-logs/fire-tests.log and emulator-tests.log. Credential confirmation is conditional on a test-owned ranchu emulator with an injected QA PIN, and is skipped on Fire. No personal device credential is requested or changed. The temporary emulator credential is removed after verification.

Both configurations lack a recognition service; the typed-search fallback is exercised. Hardware/framework detection does not establish successful camera capture, optical scans, provider selection/cancel/write or print-spooler completion. Android PDF creation/rasterization/QR decoding is tested separately. Native EXIF orientation/rotation/crop/JPEG pixels are tested; actual camera/gallery intent completion is not.

Minimum API 26, compile/target 35. Other Fire models/OS versions, rotations, accessibility settings, speech engines, OEM backup transfer and printer services remain untested. No Fire TV, Vega or non-Fire-phone distribution compatibility is claimed. Notification posting/snooze evidence does not guarantee background delivery timing under battery restrictions.


One instrumentation attempt immediately after the final emulator cold boot was killed by a process-startup ANR. System UI also timed out; the captured app main thread was idle and the test thread was still initializing JUnit. The unchanged pinned QR test passed in 4.2 seconds after boot settled. Diagnostic history is under validation/diagnostics/emulator-cold-boot-startup.*; it is distinct from the final full-suite results. Reliable cold starts under load remain part of the broader device/performance review.

A separate first full attempt had 19 UI failures while the QA emulator remained behind keyguard and the System UI ANR dialog. Those setup failures are retained in validation/diagnostics/emulator-keyguard-precondition-failure.log. After recovery, the normal launcher and unlocked keyguard state were verified visually and through window policy; the actual storage/retrieval Compose form preflight passed before the final full rerun. Old captures from failed attempts are not accepted as current evidence.
