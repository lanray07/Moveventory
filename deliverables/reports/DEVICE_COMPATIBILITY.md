# Device compatibility evidence

Current 0.6.0: Amazon KFTRWI / API 28 passes 68 declared cases with zero failures in 504.577 seconds. Ordinary-run App Tester and emulator credential scenarios are conditionally skipped; live App Tester/RVS Cloud Sandbox purchasing passed separately. No current-version emulator or broader Fire-model result is claimed. See verified-build.json and premium-billing-verification.json for source/APK hashes and scope.

Historical version 0.5.0 configurations:

| Configuration | Executed scope | Remaining checks |
|---|---|---|
| Amazon KFTRWI, API 28, 1920 × 1200 landscape, density 240 | 65 declared cases, zero failures; device-credential case conditionally skipped. Actual inventory/planning/operations, typed command review, reports, QR/PDF, notifications and 22-locale captures | Physical credentials, optical scans, real printing/camera/provider journeys, supported speech/TTS and broader Fire models |
| Owned AOSP x86_64 emulator, API 36, 1080 × 1920 portrait, density 420, airplane mode enabled | All 65 cases pass, including system credential confirmation with a temporary test-owned PIN; same worldwide capture scope | Real camera/printer/speech hardware, broader device and cold-start behavior |

Final logs are under ../android/build-logs. Fire completed in 475.809 seconds; the emulator in 493.977 seconds. Each successful run produced 217 native captures (198 worldwide and 19 focused). Three targeted command/resource checks passed on each device before the full runs. The new command-review screenshots use typed input; they do not establish successful speech recognition.

Both configurations lack a recognition service; the unavailable-service/typed-search fallback is exercised. The local assistant's typed command entry is also exercised end to end. Runtime capability detection does not establish camera capture, optical scans, provider selection/cancel/write or print-spooler completion. Native PDF creation/rasterization/QR decoding and EXIF transform/JPEG pixels are tested separately.

Credential confirmation is conditional on an owned ranchu emulator with an injected QA PIN; it is not attempted on the personal Fire device. No personal credential is requested or changed. The temporary QA PIN was removed and the owned emulator stopped after final verification.

The emulator showed a System UI startup ANR before version 0.5 testing. Wait restored the responsive launcher; an unlocked window-policy state and three actual form/resource preflights were verified before the full run. The harness now rejects a locked test device before activity tests. This settled-run evidence does not certify cold starts under load.

Version 0.4 startup/keyguard failures remain historical diagnostics. A version 0.5 screenshot-helper failure incorrectly required the Activity to retain focus while a Compose Dialog was active. Dialog captures now check the active app root; mutation/cancel/save assertions were retained and all final cases pass. Neither diagnostic is silently counted as final success.

Minimum API 26, compile/target 35. Other Fire models/OS versions, rotations, accessibility settings, speech engines, OEM transfer, background battery behavior and printer services remain untested. No Fire TV, Vega or non-Fire-phone Appstore distribution compatibility is claimed.
