# Moveventory privacy notice

Effective 6 December 2026. This notice describes development version 0.5.0. The project is maintained by [lanray07 on GitHub](https://github.com/lanray07), with source and release information in the [Moveventory repository](https://github.com/lanray07/Moveventory).

## Information you enter

Moveventory stores the moving records you choose to enter on your device. These can include household names, property addresses, box contents and locations, tasks, removal-company contacts, expenses, quotations, payment records, photos and documents. Recorded locations and delivery states are entered or confirmed by you; the app does not track a live physical location.

Recent and saved searches and search filters can also be stored locally. Use More > Preferences > Clear search history to remove that search state.

This version has no mandatory account, remote app backend, advertising or analytics service. The app does not request Android's INTERNET permission or a location permission. These facts do not prevent separately selected device services or user-requested exports from sending information elsewhere.

## Device storage and backups

The Room database and app preferences use Android app storage and are not separately encrypted by Moveventory. Saved photo and document attachments are encrypted using Android Keystore-backed keys. Camera capture, image review and exported copies can involve temporary or unencrypted files; encryption of saved attachments does not make every copy encrypted.

You can create a password-encrypted backup. The backup contains the records and saved attachments needed for restoration. Keep its password and exported file secure. Moveventory cannot recover a forgotten backup password. Automatic Android cloud/device-transfer backup is excluded in the app configuration; behavior of every manufacturer's transfer tools has not been verified.

## Microphone, camera and speech services

Microphone and camera access are requested when you choose the corresponding feature. Moveventory does not continuously listen or retain audio recordings. A device speech-recognition service processes speech and may use its own network connection and policies. Spoken readout also depends on the device's text-to-speech service. Service availability and supported languages vary; typed input and touch controls remain available.

Command interpretation inside Moveventory is local. A recognized or typed command is shown for review before a record change is saved. It is not sent to a remote AI provider by this version.

## Exports, printing and other apps

Sharing, saving or opening an exported file gives the selected destination or external app access to that copy. PDF, CSV, text, PNG and printed output are not encrypted by Moveventory. Reports exclude optional private fields by default and ask for confirmation; you control which details to include.

QR payloads contain an opaque box identifier rather than its contents. Visible labels can still show box codes/names, destinations and handling flags; contents summaries are optional. Anyone who receives a label or export can read its visible information. Printers, document providers, external viewers and speech services have their own data practices.

## Notifications and financial records

Optional reminders use generic notification text rather than household task details. Lock-screen display and delivery also depend on device settings. Recorded expenses, quotes and payments are organizational records; this development version does not process purchases, sell entitlements or collect payment-card details through a billing service.

## Retention and deletion

Records remain locally until you remove them, clear moving data through the app, clear Android app storage or uninstall the app. [Step-by-step data deletion instructions](https://github.com/lanray07/Moveventory/blob/codex/smart-finder-qr-labels/DELETE_DATA.md) explain the in-app controls and their scope. Deleting app records does not delete copies you exported, printed, shared or backed up elsewhere. Manage those copies separately. There is no remote Moveventory account to delete in this version.

## Questions and changes

Use [GitHub Issues](https://github.com/lanray07/Moveventory/issues) for general support and privacy questions. Issues are public: do not post addresses, financial details, photos, documents, backup files, passwords or other private household information. A private support channel has not been configured.

Changes to data handling should be reflected in this notice and the release information. Production policy/legal review and final store privacy declarations remain release requirements; this document does not certify legal compliance or store approval.
