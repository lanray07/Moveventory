# Inventory and finder validation

**PASS** — On both tested configurations: unique UUIDs/project codes; persisted reopen; quantity 10 → 6 + 4; full transfers update search associations; invalid transfers roll back; duplicate item names retain distinct boxes; accent/partial/CJK/Arabic index queries; portable FTS intersection; duplicate same-status suppression; invalid restore preserves data.

**PASS** — Compose journeys find coffee machine in KIT-007 with its saved destination/status, display duplicate remotes in BED-002/LIV-003 by scrolling the real list, show an empty unknown search, open box contents and Print studio, and exercise typed fallback with no speech service. Localized fixtures and actual UI are captured in four translated languages.

**NOT TESTED** — All project/room/task CRUD paths, photos/documents, multi-load reconciliation, large inventories, concurrency/stress, every archive/correction UI branch, live camera capture and full notifications. Only user-entered recorded locations are shown; no physical locating or independent delivery confirmation exists.
