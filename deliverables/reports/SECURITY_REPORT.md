# Privacy and security checks

Date: 6 December 2026. This is a scoped engineering report, not a comprehensive security audit or legal compliance assessment.

| Control / check | Status | Evidence |
|---|---|---|
| No app network permission | PASS | Instrumentation inspects the packaged permission list and rejects INTERNET. No remote AI, ad or analytics integration is configured. |
| QR payload restriction | PASS | Strict version/canonical UUID-v4 parser; tests reject external links, commands, malformed IDs and future versions. No inventory is embedded. |
| Input/relationship integrity | PASS | Room foreign keys, unique project box-code constraint, validated quantities and atomic full/partial transfers; invalid operations leave records intact. |
| Search input isolation | PASS | User text becomes encoded n-grams passed as a bound MATCH parameter. FTS operators and punctuation are not passed through. |
| Backup encryption and integrity | PASS | AES-256-GCM, random salt/IV, PBKDF2-HMAC-SHA256 with 210,000 iterations, authenticated version header; wrong-password/tamper and invalid-restore tests. Import/export capped at 30 MiB. |
| Private Android storage / backup flag | PASS | Local Room storage and preferences; manifest disables automatic app backup. No broad storage/location permission is requested. |
| Sensitive exports | PASS | Contents/notes opt-in, UUID-only QR, export confirmation, private-summary exclusion verified in PDF output. |
| Permission-free fallback | PASS | Finder UI and missing-speech fallback tested while camera/microphone grants remain absent. |
| Comprehensive secret/dependency audit | NOT TESTED | No production credentials were configured or added. A full dependency/security scan and release artifact assessment are still required. |
| Secure attachments and app lock | NOT TESTED | Not implemented. Do not advertise encrypted document/photo management or biometric lock. |
| Complete deletion and export UI | NOT TESTED | Data deletion and document-picker flows exist; all provider, cancellation and sensitive-file journeys need end-to-end review. |
| Privacy/legal assessment | NOT TESTED | GDPR/international/store assessments, real developer contact/privacy policy and final disclosures remain outstanding. |

The database itself is not separately encrypted. Device compromise, screenshots, exported copies and printed label text have different risks from password-encrypted backups. Device speech services operate under their own policies and may use network access outside the app. Explicit speech consent precedes any microphone request; no audio files are stored by this app. No end-to-end encryption or legal compliance claim is made.
