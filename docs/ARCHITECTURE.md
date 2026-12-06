# Architecture

Kotlin, Jetpack Compose and Material 3, API 26 minimum; compile/target API 35. The debug package uses `.debug` so it cannot overwrite a future production install. Release output is unsigned until a user-owned signing key is configured.

- `domain/Inventory.kt`: deterministic Unicode search normalization, encoded n-grams, rank scoring, QR payload grammar, status transition policy, decimal-safe arithmetic and label geometry.
- `data/`: Room v2 source of truth with an automatic v1 migration. Project-scoped codes have a unique constraint. UUID v4 identifiers are independent of language and printed codes. Item transfers and both affected search indexes update in one transaction. Partial transfers preserve unpacked counts and handling metadata; central room renaming updates box references without changing QR IDs.
- `AppViewModel.kt`: reactive snapshots, project selection, debounced finder and DataStore preferences. No network-based inference or fabricated inventory.
- `labels/`: shared Android Canvas rendering for PDF and PNG. QR data uses opaque UUIDs, error correction M and four-module quiet zones. The PDF draws vector modules. Label PNGs are generated at 300 DPI equivalent dimensions. PrintDocumentAdapter checks matching paper, renders off the main thread, and honors requested pages and cancellation.
- `reports/`: thirteen report categories share a privacy-filtered report model and export to Android PDF, guarded CSV or text. Native PDF pagination includes brand, title, project, date, source disclosure and page numbers.
- `TaskReminders.kt`: one periodic WorkManager job reads current task/project records. Due dates can be fixed or relative to moving day. It suppresses completed/archived tasks, duplicate due-date notifications, denied notification access and 22:00–08:00 quiet hours. Notifications contain generic private copy; system power policies can delay them.
- `MainActivity.kt`: Android document pickers for exports and encrypted backup, offline ZXing capture, push-to-talk SpeechRecognizer and opt-in TTS. Typed search remains usable without either permission.
- Compose screens: adaptive rail/bottom navigation, real inventory forms, finder, label studio, rooms, tasks, budgets, quotation records and settings. On-device template suggestions create tasks only after review.

## Privacy boundaries

No INTERNET permission, remote AI, analytics or advertising SDK is requested by application source. The device speech service is external to the app and can use its own network permissions; the app explains this before requesting microphone access. Camera and microphone are requested on user action. QR contents exclude inventory, names, addresses and values. Visible label names/destinations and optional summaries are explicitly confirmed before export.

Room uses Android private application storage; the database is not separately encrypted. AES-256-GCM backups use PBKDF2-HMAC-SHA256 (210,000 iterations), random 16-byte salts, random 12-byte IVs, versioned authenticated headers and a minimum 12-character password. Restore decrypts and validates before replacement and runs in one transaction. Automatic Android backups are disabled. Device compromise, weak passwords, screenshots and printed labels remain outside that protection.

Attachment bodies are AES-256-GCM encrypted with an Android Keystore key and stored as atomic private files. Room holds metadata and opaque file references, avoiding large CursorWindow rows on Fire OS. Accepted types are PDF, JPEG, PNG and WebP, up to 5 MiB per file, with MIME/signature checks. Deletions remove corresponding encrypted files, rollback removes newly staged files, and startup clears encrypted orphans. A non-exported read-only provider streams decrypted bytes through five-minute random URI grants; viewing requires explicit confirmation. A trusted viewer can retain a copy.

`snapshot()` is an internal database view and may contain device-local attachment references. `exportSnapshot()` creates portable attachment data for password encryption, checking the aggregate 30 MiB backup bound before loading all file bodies. External backups reject private-file references. Restore authenticates file contents and encrypts portable files under the receiving device key before committing records. Internal restore failures preserve current data and clean staged files.

Optional app locking uses the system device-credential activity. Records stay behind a lock screen at cold launch and after backgrounding; screenshot/recents protection is enabled while locking is configured. It requires a secure device PIN, password or pattern and does not introduce a custom PIN or claim biometric support.

## Current boundaries

Amazon purchasing, remote AI, expanded voice intents, automatic sync and carrier integrations are not connected. Trips record manual confirmations rather than live tracking. Pricing and free limits remain unapproved recommendations. Some detailed master-brief fields and assistant/management workflows still need expansion; see `PRODUCTION_PLAN.md`. Displayed stock layouts are geometric templates, not certified commercial adhesive products. Translation coverage is measured separately from human review. See the release-readiness report for verification evidence.
