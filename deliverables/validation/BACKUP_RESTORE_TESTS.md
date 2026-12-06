# Backup and restore validation

Native regressions exercise AES-GCM round-trip, wrong-password/tamper rejection, UUID/history/search preservation, relational rollback, legacy v1-to-v2 database migration, encrypted attachment restore under independent keys, private file-reference rejection and attachment lifecycle cleanup. Attachment boundary regressions cover up to 5 MiB.

The password backup envelope is capped at 30 MiB on import/export; passwords require at least 12 characters. Portable backups contain attachment bytes inside the password-encrypted envelope; destination files are re-encrypted with the local Keystore key. Source-private file references are not portable backup content.

Complete document-provider selection/cancel/overwrite journeys, huge/adversarial backups, actual manual cross-device transfer and future migrations remain untested. Room metadata is not separately encrypted. There is no automatic cloud sync.
