# Moveventory privacy notice

Effective 7 December 2026. This notice describes version 0.6.0 in preparation, including optional Premium billing when configured. The older 0.5.0 draft does not provide purchasing. The project is maintained by [lanray07 on GitHub](https://github.com/lanray07), with source and release information in the [Moveventory repository](https://github.com/lanray07/Moveventory).

## Information you enter

Moveventory stores the moving records you choose to enter on your device. These can include household names, property addresses, box contents and locations, tasks, removal-company contacts, expenses, quotations, payment records, photos and documents. Recorded locations and delivery states are entered or confirmed by you; the app does not track a live physical location.

Recent and saved searches and search filters can also be stored locally. Use More > Preferences > Clear search history to remove that search state.

No Moveventory account, advertising service or product-analytics service is required. Version 0.6.0 requests Android’s INTERNET permission for optional Amazon purchasing and receipt verification. It does not request location permission. Device services and user-requested exports can also send information elsewhere.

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

Optional reminders use generic notification text rather than household task details. Lock-screen display and delivery also depend on device settings. Recorded moving expenses, quotes and payments are organizational records. Optional Premium purchases are handled by Amazon; Moveventory does not collect payment-card numbers or Amazon passwords.

## Optional Premium purchases

When billing is configured, Amazon supplies the localized price and processes the purchase. The app uses an app-specific Amazon user identifier and receipt identifier to verify ownership through our HTTPS receipt-verification service and Amazon’s Receipt Verification Service. These identifiers and the configured product SKU are sent for purchase verification; household records, item names, property addresses, photos and documents are not included in these requests. Network providers necessarily process connection information such as IP addresses. Amazon applies its own account, payment and transaction policies.

The verification service is hosted on Cloudflare Workers and checks the receipt with Amazon before returning a signed, expiring access record. It does not maintain a household database or an application receipt database. Application code does not log receipts or shared secrets; Worker application logs and traces are disabled. Cloudflare can process connection information and retain infrastructure/security information under its own policies. A short-lived edge rate limit uses a hash of the connecting IP address to limit abuse.

An encrypted local record stores the Amazon user/receipt identifiers, signed verification result and verification time. It is excluded from automatic app backup. Premium can remain verified offline for up to 30 days; reconnecting allows purchases, refunds and account changes to be checked. This is a one-time purchase, not a subscription. Existing moving records, basic exports and password-encrypted backup stay accessible when Premium is unavailable.

## Retention and deletion

Records remain locally until you remove them, clear moving data through the app, clear Android app storage or uninstall the app. [Step-by-step data deletion instructions](https://github.com/lanray07/Moveventory/blob/codex/smart-finder-qr-labels/DELETE_DATA.md) explain the in-app controls and their scope. Deleting app records does not delete copies you exported, printed, shared or backed up elsewhere. Manage those copies separately. There is no remote Moveventory household account to delete. The local deletion action also clears the local purchase-verification cache. Amazon retains its own transaction records; deleting app data does not cancel or refund an Amazon purchase. Use Amazon’s account and support controls for those records. Restoring purchases can recreate the local verification cache.

## Questions and changes

Use [GitHub Issues](https://github.com/lanray07/Moveventory/issues) for general support and privacy questions. Issues are public: do not post addresses, financial details, photos, documents, backup files, passwords or other private household information. A private support channel has not been configured.

Changes to data handling should be reflected in this notice and the release information. Production policy/legal review and final store privacy declarations remain release requirements; this document does not certify legal compliance or store approval.
