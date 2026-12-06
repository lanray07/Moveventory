# Printable label validation

**PASS** — Actual Android Canvas/PdfDocument output, not desktop substitute PDFs. A4: 595 × 842 pt; Letter: 612 × 792 pt; single 150 × 110 mm paper: 425 × 312 pt. Integer PDF dimensions round to the nearest point. Label coordinates use physical millimetres.

**PASS** — Five distinct saved boxes across four templates: 2 A4 pages, 2 Letter pages, 5 single pages and 2 partially-used-sheet pages. All 20 printed QR instances digitally decode to the correct fixture records. Native Android and independent PyMuPDF rendering were exercised. All 11 pages were rendered for visual inspection; text bounds and exclusion of the private-summary marker were checked. Full label PNG export is generated at 300 DPI equivalent pixel dimensions.

**PASS** — Printable names/codes, room destinations, handling text, high-contrast QR modules and blank quiet zones. Contents and free-text notes are excluded by default. Box codes/names, destinations and handling flags can appear on the visible label; QR payloads still contain only an opaque identifier. The app asks for confirmation before export, and selecting private summaries is explicit. The preview preflights all selected records before enabling batch export. Print rendering runs away from the main thread, with cancellation checks; full print-spooler interaction remains unverified.

**NOT TESTED** — Physical paper/adhesive alignment, printer scaling, ink quality, native print-spooler completion, specific commercial label products and very large batches. Individual PNG/PDF document-picker UI selection needs further end-to-end testing.

Print at 100% / actual size with fit-to-page disabled. Test one sheet, measure label placement and margins, and scan the physical QR on the intended device. Record printer, driver, stock dimensions, orientation, scaling, scan distance and lighting. PDF export is the fallback when printing services are unavailable. Do not claim physical printing approval from the digital results.

The final Fire label/report exports were also rendered by Poppler: 17 pages from five PDFs. The full contact sheet was inspected separately from Android/PyMuPDF rendering. This is an additional digital rendering check, not physical printing approval.

A retained UUID exposed a valid default-mask symbol that normal ZXing detection missed on both PDF rendering and clean integer-sized bitmaps. Generation now checks normal detection at 4/8/15 pixels per module and tries the standard alternative masks when necessary. Three JVM regressions cover the retained payload, 128 seeded UUIDs at all three scales and cache isolation. The native PDF fixture pins that UUID across all layouts. No pure-barcode decoding shortcut is used for acceptance. Physical scans remain untested.
