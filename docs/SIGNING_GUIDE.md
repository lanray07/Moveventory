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

The candidate was retained in the Amazon draft. Publishing and review submission remain unauthorized. Billing integration, fresh signed-install/device and physical print checks, native-language and policy reviews remain release gates.
