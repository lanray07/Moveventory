# Device compatibility evidence

Version 0.2.0 configurations:

| Configuration | Validation scope | Remaining checks |
|---|---|---|
| Amazon KFTRWI, API 28, 1920 × 1200 landscape, density 240 | Native inventory/operations/attachment/report/UI suite; 22 locale capture journeys | Physical credential confirmation, optical scan, actual printer, notification delivery and speech/TTS |
| Owned AOSP x86_64 emulator, API 36, 1080 × 1920 portrait, density 420, airplane mode enabled | Same suite plus successful system credential confirmation | Real hardware camera/printer/speech and broader device behavior |

Final counts/outcomes are in `../android/build-logs/fire-tests.log` and `emulator-tests.log`. Each suite declares 32 cases; the credential case requires a test-owned emulator PIN and is skipped on the physical Fire. No personal device credential is requested or injected.

Both devices report no speech-recognition service; the actual typed-search fallback is tested. Camera hardware/printing-framework detection is capability evidence only. Fire PDF document creation resolves to DocumentsUI; provider selection/write/cancel and print-spooler completion are not proven by resolution. Native PDF generation/rasterization/QR decoding is tested separately.

Minimum API 26, compile/target 35. Other Fire models/OS versions, rotations, accessibility settings, speech engines and printer services remain untested. No Fire TV, Vega or Amazon non-Fire-phone distribution compatibility is claimed.

During the screenshot-only rerun after emulator reboot, Quickstep and System UI ANR dialogs obscured the app. The foreground assertion correctly rejected those runs. The system dialogs were closed and app focus confirmed before retrying. This is emulator environment evidence, not a demonstrated Moveventory ANR. Full native suites had already passed before reboot.
