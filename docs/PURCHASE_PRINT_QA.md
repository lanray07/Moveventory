# Purchase/refund and label printing checks

## Automated scope

`BillingRevocationInstrumentedTest` uses synthetic Amazon SDK receipts and an explicit cached-state fixture. It proves that cancellation removes the matching cached entitlement and does not remove a newer, unrelated repurchase. It does not prove Amazon ownership, charging or a real refund. The older-receipt case failed before the fix and passed afterward on KFTRWI/API 28.

`LabelPrintOutputInstrumentedTest` renders the real Android PDF output for a selected middle page, checks all four expected QR identifiers at 150 and 300 DPI after conversion to monochrome, and checks that cancelling a batch emits no partial printable PDF. Existing inventory tests cover A4, Letter, single labels and partially used sheets.

The PDF inspection tool checks paper dimensions, page count, text bounds and exclusion of private contents. These checks do not certify a printer, paper stock, optical scan or Android print-service implementation.

## Physical A4 proof

`python tools/prepare_print_proof.py` creates one proof from the app's actual exported A4 PDF. It preserves the four labels and adds a 100 mm calibration line below them. Existing proof files are preserved; use `--out` for a fresh output.

On 7 December 2026, one copy of `output/pdf/Moveventory-A4-print-proof.pdf` was dispatched through Adobe Acrobat to the Epson WF-4820 network queue. The observed settings were A4, Actual size, one copy and single-sided. The print dialog closed and the Windows queue was subsequently empty. The owner confirmed that the page printed. All four printed QR codes were then read by the Fire tablet camera and opened their matching temporary demo boxes; the optical test passed in 64.101 seconds. The 100 mm calibration line has not been measured. No additional sheets were sent.

Measure the calibration line between its outer ticks: target 100 mm. Check that the four labels are sharp and unclipped. Scan KIT-001, LIV-001, BED-001 and OFF-001 individually. Their payloads begin `MOVEVENTORY:V1:` and contain opaque test identifiers rather than website links. The owner’s normal phone camera reported “no usable data found”; this does not establish an optical decoding failure, because generic cameras need not offer an action for this private data format. Use Moveventory’s in-app scanner. An unknown-box message is expected when the receiving app does not have the corresponding test database; it is not evidence that QR detection failed.

## Remaining production boundary

Amazon App Tester and RVS Cloud Sandbox simulate purchases; no real money moves. Charged purchase/refund checks require an eligible Amazon account, an available store build and the owner's participation. Never use the sandbox key or HTTP bridge in a release. The historical submitted 0.6.0 APK remains a separate immutable artifact. On 7 December 2026, after owner authorization, the verified signed 0.6.1 APK replaced it and Amazon confirmed Submitted, version code 7. See deliverables/validation/amazon-production-submission-0.6.1.json.

## Extended sandbox result

On KFTRWI/API 28, the extended Amazon App Tester/live RVS Cloud Sandbox journey passed in 17.851 seconds: fresh purchase, restore, valid-cache outage behavior, unverified outage denial, recovery, cancellation during a verifier outage, and refusal to restore a cancelled purchase. Its preflight also cancelled only the matching older Moveventory test receipt before repurchasing. The original Amazon User 1 selection, original SKU fixture (SHA-256 4a4101e60d85bc825715a951cf1dbab03abf41347fc8363a9d09983635f06d68), empty sandbox property and absence of the QA reverse tunnel were restored. No other app’s transactions were reset. The disposable local bridge was stopped.

## Physical scan automation

`PhysicalLabelScanTest` is opt-in with `-e manual_print_scan true`. Pass `-e auto_reopen_scanner true` to reopen the camera after each result while the owner points it at each label. It accepts all four in any order, records code-only progress, injects no scan results, and removes only its temporary project. It uses an androidTest-only Premium fixture. The original manual windows expired before all four scans; the final automated-reopening window passed all four. Camera diagnostic images are excluded from GitHub.

The production-configured 0.6.1 build also passed eight targeted device tests in 40.733 seconds, then updated the existing signed production installation and launched successfully. The 0.6.1 APK has SHA-256 `4db5617526a2cdd2e2ce914b385155e6505a796f010742f2521df3e91921a8ef`. This follow-up does not claim a full worldwide UI rerun.

The owner explicitly chose to keep this run free. No charged production purchase or real refund was attempted. Both code CI runs passed; the latest is https://github.com/lanray07/Moveventory/actions/runs/47817966119. Private camera-preview diagnostics were removed from the device and local temporary folder and were never added to GitHub.
