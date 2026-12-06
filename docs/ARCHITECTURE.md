# Architecture

Kotlin, Jetpack Compose and Material 3, API 26 minimum; compile/target API 35. The debug package uses `.debug` so it cannot overwrite a future production install. Release output is unsigned until a user-owned signing key is configured.

- `domain/Inventory.kt`: deterministic Unicode search normalization, encoded n-grams, rank scoring, QR payload grammar, status transition policy, decimal-safe arithmetic and label geometry.
- `data/`: Room source of truth. Project-scoped codes have a unique database constraint. UUID v4 identifiers are independent of language and printed codes. Item transfers and both affected search indexes update within one SQLite transaction. Full and partial transfers preserve history.
- `AppViewModel.kt`: reactive snapshots, project selection, debounced finder and DataStore preferences. No network-based inference or fabricated inventory.
- `labels/`: shared Android Canvas rendering for PDF and PNG. QR data uses opaque UUIDs, error correction M and four-module quiet zones. The PDF draws vector modules. Label PNGs are generated at 300 DPI equivalent dimensions. PrintDocumentAdapter checks matching paper and honors requested pages and cancellation.
- `MainActivity.kt`: Android document pickers for exports and encrypted backup, offline ZXing capture, push-to-talk SpeechRecognizer and opt-in TTS. Typed search remains usable without either permission.
- Compose screens: adaptive rail/bottom navigation, real inventory forms, finder, label studio, rooms, tasks, budgets, quotation records and settings. On-device template suggestions create tasks only after review.

## Privacy boundaries

No INTERNET permission, remote AI, analytics or advertising SDK is requested by application source. The device speech service is external to the app and can use its own network permissions; the app explains this before requesting microphone access. Camera and microphone are requested on user action. QR contents exclude inventory, names, addresses and values. Visible label names/destinations and optional summaries are explicitly confirmed before export.

Room uses Android private application storage; the database is not separately encrypted. AES-256-GCM backups use PBKDF2-HMAC-SHA256 (210,000 iterations), random 16-byte salts, random 12-byte IVs, versioned authenticated headers and a minimum 12-character password. Restore decrypts and validates before replacement and runs in one transaction. Automatic Android backups are disabled. Device compromise, weak passwords, screenshots and printed labels remain outside that protection.

## Current boundaries

No Amazon purchase connection, secure attachments, app lock, WorkManager notifications, payment reconciliation UI, remote AI, automatic sync, shipping integrations or complete reports are implemented. Room names are stored in box records; editing a name centrally is not yet supported. Displayed stock layouts are geometric templates, not certified commercial adhesive products. Translation coverage is measured separately from human review. See release-readiness report for evidence.
