# Backup and restore validation

**PASS** — Both device configurations execute AES-GCM encrypted snapshot round-trip, wrong-password rejection, modified-ciphertext rejection, preservation of box UUIDs/history/search and invalid relational restore rollback. Persisted database reopening resolves the same QR identifier.

**PASS** — Restore validates before replacing records and uses a Room transaction. Version header and size limits are checked. Both export and import enforce a 30 MiB limit. Passwords must have at least 12 characters; password CharArray copies are cleared after key derivation/use.

**NOT TESTED** — Complete document-provider selection/cancellation/overwrite journeys, huge or adversarial backups, attachment transfer, all future schema migrations and actual cross-device manual transfer. Attachments are not implemented. Room storage itself is not separately encrypted. External backup copies require the user’s password and appropriate handling; there is no automatic cloud sync.
