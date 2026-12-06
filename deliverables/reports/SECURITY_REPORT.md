# Scoped privacy and security evidence

Date: 6 December 2026. This is engineering evidence, not a full audit or legal assessment.

Tested controls include no packaged INTERNET permission; canonical versioned UUID-only QR payloads; bound search parameters; transactional transfers and relational restore validation; password-encrypted AES-256-GCM backups with PBKDF2-HMAC-SHA256 (210,000 iterations), wrong-password and tamper rejection; CSV formula protection; private-field export defaults; and inventory/search/reminder-marker erasure through the actual UI.

Attachment bodies use Android Keystore AES-256-GCM in private files, with MIME/signature validation and a 5 MiB per-file limit. Streaming regressions cover 1 KiB through 5 MiB and restore under an independent key. A nonexported provider supplies temporary read-only grants; native tests verify reads, metadata, write rejection and denial after deletion. Backup export decrypts bodies only into the password-encrypted snapshot, caps the complete envelope at 30 MiB, and restore re-encrypts with the destination key. Private file references are rejected in external backups. Staged/orphan cleanup is implemented.

Optional app lock uses system device credentials and secure-window flags. Successful confirmation is tested on the owned API 36 emulator; physical Fire confirmation and all background/race/accessibility cases remain unverified. Notification text is generic. Deletion clears markers, cancels work and notifications; actual delivery timing and concurrency stress remain untested.

Room metadata and preferences are not separately encrypted. Unlocked-device compromise, external viewers, screenshots, exported copies and printed text require separate consideration. Device speech services have their own policies; this app stores no voice recordings. Comprehensive dependency/secret review, adversarial/stress tests, document-provider/viewer matrix, final privacy policy/contact details and international legal/store assessments remain outstanding. No production secrets, remote AI, billing or tracking services are configured.
