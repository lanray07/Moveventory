# QR validation

**PASS** — Domain grammar accepts only `MOVEVENTORY:V1:<canonical lowercase UUID-v4>`. External URLs, unsupported versions, non-UUID codes and malformed payloads are rejected. The payload contains no box name, address, inventory, value or personal name.

**PASS** — On Amazon KFTRWI / API 28 and the offline API 36 emulator, 20 labels in A4, Letter, single and used-sheet PDFs decode after real Android PdfRenderer rendering. Decoded IDs resolve to the displayed saved box names in the fixture database. Standalone QR and full label PNG also decode. Generation uses error correction M and four-module quiet zones. IDs survive encrypted restore and persistent database reopening.

**NOT TESTED** — Optical camera scanning, damaged/low-light labels, physical print scans and other Fire camera models. No automatic URL or command execution is implemented. An unknown local ID produces an unavailable-record message rather than invented contents.

Sample PDFs contain fictional records generated in an isolated test database. Those records are not preloaded in the installed application. Scanning a sample on a device without its records correctly cannot retrieve the fixture inventory. Create your own boxes and labels in the app for a real personal workflow.
