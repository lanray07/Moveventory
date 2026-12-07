# Purchase/refund and label printing checks

## Automated scope

`BillingRevocationInstrumentedTest` uses synthetic Amazon SDK receipts and an explicit cached-state fixture. It proves that cancellation removes the matching cached entitlement and does not remove a newer, unrelated repurchase. It does not prove Amazon ownership, charging or a real refund. The older-receipt case failed before the fix and passed afterward on KFTRWI/API 28.

`LabelPrintOutputInstrumentedTest` renders the real Android PDF output for a selected middle page, checks all four expected QR identifiers at 150 and 300 DPI after conversion to monochrome, and checks that cancelling a batch emits no partial printable PDF. Existing inventory tests cover A4, Letter, single labels and partially used sheets.

The PDF inspection tool checks paper dimensions, page count, text bounds and exclusion of private contents. These checks do not certify a printer, paper stock, optical scan or Android print-service implementation.

## Physical A4 proof

`python tools/prepare_print_proof.py` creates one proof from the app's actual exported A4 PDF. It preserves the four labels and adds a 100 mm calibration line below them. Existing proof files are preserved; use `--out` for a fresh output.

On 7 December 2026, one copy of `output/pdf/Moveventory-A4-print-proof.pdf` was dispatched through Adobe Acrobat to the Epson WF-4820 network queue. The observed settings were A4, Actual size, one copy and single-sided. The print dialog closed and the Windows queue was subsequently empty. The owner confirmed that the page printed. The measured line length and all four optical scans remain unconfirmed. No additional sheets were sent.

Measure the calibration line between its outer ticks: target 100 mm. Check that the four labels are sharp and unclipped. Scan KIT-001, LIV-001, BED-001 and OFF-001 individually. Their payloads begin `MOVEVENTORY:V1:` and contain opaque test identifiers rather than website links. The owner’s normal phone camera reported “no usable data found”; this does not establish an optical decoding failure, because generic cameras need not offer an action for this private data format. Use Moveventory’s in-app scanner. An unknown-box message is expected when the receiving app does not have the corresponding test database; it is not evidence that QR detection failed.

## Remaining production boundary

Amazon App Tester and RVS Cloud Sandbox simulate purchases; no real money moves. Charged purchase/refund checks require an eligible Amazon account, an available store build and the owner's participation. Never use the sandbox key or HTTP bridge in a release. The currently submitted 0.6.0 APK is a separate immutable artifact; a source fix does not update that Amazon binary automatically.

## Extended sandbox result

On KFTRWI/API 28, the extended Amazon App Tester/live RVS Cloud Sandbox journey passed in 17.851 seconds: fresh purchase, restore, valid-cache outage behavior, unverified outage denial, recovery, cancellation during a verifier outage, and refusal to restore a cancelled purchase. Its preflight also cancelled only the matching older Moveventory test receipt before repurchasing. The original Amazon User 1 selection, original SKU fixture (SHA-256 4a4101e60d85bc825715a951cf1dbab03abf41347fc8363a9d09983635f06d68), empty sandbox property and absence of the QA reverse tunnel were restored. No other app’s transactions were reset. The disposable local bridge was stopped.
