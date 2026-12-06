# Device compatibility evidence

| Configuration | Core tests | Camera | Speech recognition | Printing |
|---|---|---|---|---|
| Amazon KFTRWI, API 28; landscape 1920 × 1200, density 240 | PASS — 17 tests | Hardware detected; optical scanning NOT TESTED | Service absent; typed-search fallback PASS | Framework detected; physical print/spooler NOT TESTED |
| Android SDK x86_64 emulator, API 36; 1080 × 1920, density 420; airplane mode on | PASS — 17 tests | Emulated capability only; optical scanning NOT TESTED | Service absent; typed-search fallback PASS | Framework detected; physical printing NOT TESTED |

The emulator initially displayed a System UI ANR overlay after resource pressure during boot. App semantics tests passed underneath it, so those first captures were not accepted as clean visual evidence. The environment was recovered and the capture helper now requires the app window to have foreground focus. A Fire OS accessibility-root cache was unsuitable for this check after locale changes, so live window focus is used. Both configurations then passed all 17 tests again, and clean captures replaced the earlier files. This is not evidence of a Moveventory process ANR.

The Fire document-creation intent resolves to `com.android.documentsui/.picker.PickActivity` for PDF. This confirms an installed picker, not a completed provider write/print job. Actual Android PDF generation/rendering/decoding is tested independently.

Minimum API is 26; compile/target API is 35. Other device models, Fire OS builds, orientations, accessibility settings, native speech/TTS engines and printer services are NOT TESTED. Fire TV and non-Android Vega compatibility are not claimed. Amazon ended Appstore distribution on non-Amazon Android devices; the emulator test does not imply an available Amazon phone distribution route.
