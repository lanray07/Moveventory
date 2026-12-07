# Moveventory implementation plan

Native Kotlin / Compose / Room, API 26 minimum. Core inventory works offline without a mandatory account. Premium purchase verification requires Amazon account services and networking. No mandatory Google services, location or cloud AI.

1. Establish reproducible Android build and relational inventory.
2. Prioritize Smart Box Finder: Unicode normalization, indexed token search, relevance ranking, duplicate item results, scope filters, saved searches, and live updates after item transfers.
3. Prioritize labels: versioned opaque QR IDs, strict parsing, offline camera/manual lookup, A4/Letter/custom sheets, privacy defaults, integer-module QR rendering, PNG/PDF export, preview, printing fallback.
4. Connect projects, rooms, box contents, movement history, tasks, decimal-safe finance and backup/restore.
5. Add runtime voice capability detection, localization resources, accessibility and tablet navigation.
6. Build, test domain rules, persist/reload, decode rendered labels and capture real emulator UI. Document unsupported/release-blocking capabilities explicitly.

The owner approved £7.99 lifetime Premium, SKU moveventory_premium_lifetime, one free active project and 20 free boxes. Purchasing/restore and verification are implemented and tested with App Tester/live RVS Cloud Sandbox. Production service deployment, store activation, trademark clearance, physical printing, native review and the broader Fire matrix still require evidence. Test fixtures must be distinguished from purchasing evidence.
