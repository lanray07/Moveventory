# Master-brief coverage and remaining scope

This matrix distinguishes implemented engineering from the full brief. It is not a production-readiness certificate. See `RELEASE_READINESS.md` for executed checks.

| Area | Implemented in this build | Remaining scope |
|---|---|---|
| Native foundation | Kotlin/Compose/Room, offline data, light/dark themes, responsive navigation, original icon/artwork | Broader accessibility, performance and supported Fire-model matrix |
| Onboarding | Localized illustrated welcome and project creation | Full guided onboarding sequence and first-run preferences |
| Projects | Create/edit, date/budget/currency/estimated boxes, switch, archive/unarchive | Structure duplication, individual project deletion, packing/completion dates, full project statuses/notes and linked company workflow |
| Properties/household | Project-scoped property labels/addresses and member records; task ownership | Detailed room/property bindings and expanded household workflows |
| Rooms | Custom rooms, central rename with box/index updates, recorded/packed counts | Property, icon, colour, planned counts, notes, room checklists and complete room management |
| Boxes | CRUD, unique codes/UUIDs, room/destination, flags, status/location history, QR, encrypted photo/document association | Dimensions, weight/units, packing dates and separate advanced priority metadata |
| Belongings | Names, quantity/category/tags/description, partial/full transfer, condition, unit value/currency, handling flags, unpacked quantities | Measurement units, compatible-record merging, unboxing into loose-item records, direct item-photo links |
| Loose inventory | Furniture/loose items with quantity, destination, move/donate/sell/recycle/keep plan and notes | Integration with transfer/merge history and disposal-specific detail |
| Smart Box Finder | Indexed Unicode/partial multiword search; duplicate items; relevance; room/status/fragile/open-first/outstanding filters; recent/saved searches; live transfer updates | Large-inventory benchmarks and native-language terminology review |
| QR/labels | Strict versioned opaque IDs, offline lookup, templates/custom dimensions, partial sheets, previews, PDF/PNG, privacy options, background print rendering | Physical stock/printer/optical scan trials and unsupported/damaged-camera journey matrix |
| Trips/reconciliation | Expected box assignments, individual loading/delivery confirmations, departure/arrival, not-loaded/awaiting/delivered counts, idempotency | Dedicated rapid scan-to-trip workflows and broader moving-day command actions |
| Unpacking | Per-item counts, box status update, open-first filters, condition/value metadata | Full priority recommendation and room completion workflows |
| Tasks/reminders | CRUD, completion, ownership/notes, dates/relative offsets, private approximate reminders, fixed quiet hours | Category/phase/template library, customizable quiet hours, storage/document reminders and real notification-delivery matrix |
| Assistant/voice | Reviewable local room-task template, push-to-talk search review, optional readout, service detection/fallback | Broader plans/assistant and structured commands; optional backend AI configuration; successful supported speech/TTS tests |
| Budget/payments | Decimal-safe multi-currency estimates/actuals, currency precision/input, quote payments/refunds, net spend/balances | Full expense category/date/document workflows, historical payment editing policy and expanded financial UI tests |
| Companies/quotes | Contact directory, quote amounts/services, comparison ordering, payments/outstanding balances | Quote dates/expiry, deposits requested, structured services/exclusions/insurance/cancellation fields, company booking/status, comparable-price analysis and linked documents |
| Storage | Provider/unit/cost/currency/dates/notes/archive, box placement, rename propagation | Renewal suggestions, detailed cost projections and contract/payment links |
| Attachments | Keystore AES-GCM private files, MIME/signature/size checks, temporary read-only viewer grants, delete/restore lifecycle | Direct capture/gallery, full item/quote/document classification and expiry/renewal workflows; external viewer/provider matrix |
| Reports | All 13 named report categories; PDF/CSV/text; private-field options; confirmation; formula protection; pagination | Richer tables/charts and all provider/share/cancellation journeys; largest supported dataset benchmarks |
| Security/backup | Private app storage, encrypted files/password backups, validation/atomic restore, data deletion, optional device credentials | Comprehensive audit/legal assessment, large backup stress tests, physical-device credential and transfer/UI matrix; database itself is not separately encrypted |
| Worldwide localization | 324 strings and plural resources across 22 variants; local number entry; RTL; eight native capture scenes per locale | Native-language/regional review, full long-text/accessibility/help/library-string checks; drafts must not be advertised as reviewed |
| Assets/listing | Original brand assets, native Fire screenshot candidates, localized metadata/headline drafts, packaging checks | Final promotional/marketing package, approved copy and store-account validation |
| Monetization | Explicit unavailable state; proposed commercial terms remain unenforced | Amazon SDK, approved SKU/authentication key, receipt-verification service, entitlements, purchase/restore/error/refund sandbox tests |
| Release/operations | Build/unit/lint automation, device harnesses, optional owner signing configuration, hash manifest | Owner signing key verification, monitoring/analytics decisions, final privacy/support information and authorized store submission |

Do not infer that every detailed master-brief feature is complete because a category has a functional screen. No live location, independent delivery verification, reviewed worldwide language support, production purchase availability or store approval is claimed.
