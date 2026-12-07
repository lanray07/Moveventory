# Production signing

A dedicated owner-authorized Moveventory identity was created and verified on 7 December 2026. The public SHA-256 fingerprint is pinned in SIGNING_CERTIFICATE.json. Private key and recovery material stay outside this repository. Preserve the same identity for future updates.

The protected local recovery folder contains a plaintext credential record under restricted Windows ACLs. Its same-disk duplicate is not disaster recovery. The owner must preserve an independently encrypted offline copy or use a trusted password manager and secure key storage. Do not upload private recovery material to GitHub or send passwords in chat.

## Local workflow

Use JDK 17 and installed Android SDK Build Tools. Set ANDROID_HOME or use --sdk. Build :app:assembleRelease with the committed wrapper. The optional Gradle signing environment variables are documented in .env.example; leave all four empty to build unsigned. The following CLI supports the separately verified signing path:

```powershell
python tools/sign_release.py preflight
python tools/sign_release.py inspect-key --keystore <outside-repository-path> --alias <alias>
python tools/sign_release.py sign --keystore <outside-repository-path> --alias <alias> --expected-cert-sha256 <pinned-fingerprint> --out <new-output.apk>
python tools/sign_release.py verify --apk <signed-output.apk> --expected-cert-sha256 <pinned-fingerprint>
```

Passwords use hidden interactive terminal prompts or the existing private MOVEVENTORY_SIGNING environment variables. Noninteractive use without configured passwords is refused. Existing outputs are never overwritten. The helper rejects debuggable packages, debug keys and unexpected certificates, aligns before signing, verifies the delivered copy, and creates a public .signing.json report. Neither it nor CI submits or publishes.

Run python -m unittest discover -s tools -p 'test_*.py' for guards and python tools/signing_smoke_test.py after an unsigned release build for real-tool verification with disposable QA keys. CI uses only those temporary QA keys.

The production candidate is local at deliverables/android/release/Moveventory-release.apk and ignored by Git. The public report records its hash. package_delivery.py preserves and verifies separately signed candidates; it refuses stale build evidence or mismatched fingerprints instead of overwriting owner work.

The older 0.5.0 candidate is retained locally for provenance. The production-configured 0.6.0 candidate is deliverables/android/release/Moveventory-0.6.0-production.apk, with a separate public signing report. The owner authorized submission after Premium billing preparation; the current console outcome is recorded in the submission worksheet. Physical printing, broader devices, native-language review and active production purchase tests remain unverified.

Fresh signed candidate installation and startup passed on the physical KFTRWI/API 28 tablet. The installed APK hash and certificate match the candidate; activity resumed with no observed fatal/ANR lines. See deliverables/validation/signed-release-fire-startup.json. Camera, speech, printing, purchase and full release journeys are not covered by this check. The owned QA emulator did not become online and was stopped.

The verifier accepts numbered, SDK-range and Build Tools 37 scheme-prefixed signer labels, requires exactly one signer, and checks every reported certificate against the pin. SDK-range labels are emitted by the Android [apksigner implementation](https://android.googlesource.com/platform/tools/apksig/+/refs/heads/main/src/apksigner/java/com/android/apksigner/ApkSignerTool.java). Unknown or mismatched identities fail closed.

The checksum-verified official Build Tools 37 apksigner JAR passed all four real signing scenarios locally and independently verified the owner APK. See deliverables/validation/apksigner37-compatibility.json; the Windows SDK 36 workflow was also verified.

The 0.6.1 follow-up is separately signed at deliverables/android/release/Moveventory-0.6.1-production.apk. Its signature pin, 16K alignment, installed hash and startup are verified; see deliverables/validation/purchase-print/signed-release-startup.json. Previous 0.5.0 and 0.6.0 artifacts remain intact. The owner subsequently authorized replacement; Amazon confirmed this 0.6.1 artifact as Submitted on 7 December 2026. See deliverables/validation/amazon-production-submission-0.6.1.json.
