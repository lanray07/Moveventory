# Backup and restore validation

Native regressions exercise AES-GCM round-trip, wrong-password/tamper rejection, identity/history/search preservation, relational rollback, v1/v2/v3-to-v4 schema migration, planning metadata preservation, encrypted attachment restore under independent keys and private file-reference rejection. Attachment boundary regressions reach 5 MiB; replaced/deleted document grants are rejected.

The password backup envelope is capped at 30 MiB; passwords require at least 12 characters. Portable backups carry attachment bytes inside the password-encrypted envelope and restore under destination Keystore encryption. All planning links are validated before confirmed transactional replacement. Legacy backups receive empty optional planning metadata.

Cloud/device-transfer configuration excludes app backup domains. Actual OEM transfer, provider selection/cancel/overwrite, huge/adversarial backups, manual cross-device transfer and future migrations remain untested. Room metadata is not separately encrypted; there is no automatic cloud sync.

New storage placements, structured loose metadata and member/room links participate in encrypted restore and project erasure. Schema-3 legacy room assignments remain readable; backups missing the new optional collections receive empty defaults. Invalid foreign storage links are rejected before replacement.
