# Inventory and finder validation

Native tests cover unique UUIDs/project codes, persistent reopen, partial/full transfers, atomic search updates, duplicate names, Unicode/partial matching, portable FTS intersection, status history and invalid restore rollback. Planning tests cover project structure duplication/deletion, room links, strict compatible merges, unboxing quantities/history, encrypted planning backups and schema migration.

Compose journeys exercise Finder results, duplicate remotes, empty searches, scrollable box contents/label preview, trip loading/delivery confirmation, room planning forms, relative task dates, configurable quiet hours, notification snooze, data erasure and missing-speech fallback. Worldwide journeys capture nine scenes in 22 variants. The owned emulator additionally exercises system credential confirmation.

The large fixture contains 1,000 boxes and 10,000 belongings; per-device benchmark JSON separates index rebuild from query latency. It does not establish a sustained-load or maximum-capacity guarantee. Locations and delivery confirmations remain user-entered.

All CRUD branches, physical optical scans/camera/printers, external providers, background timing, concurrency and accessibility scenarios are not comprehensively tested. See MASTER_BRIEF_COVERAGE.md for remaining scope.

Version 0.4 regressions cover transactional UI snapshot consistency, outstanding quantities behind legacy completed statuses, household multi-room forms, reviewed supply-list insertion and actual stored-loose search/retrieval forms. Unboxing/reboxing preserves quantities, unit/category/tags/condition/value/handling flags; active storage blocks reboxing until confirmed retrieval.
