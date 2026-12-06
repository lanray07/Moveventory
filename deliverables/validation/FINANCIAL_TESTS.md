# Financial calculation validation

**PASS** — JVM tests verify:

| Case | Result |
|---|---|
| 34 / 50 planned boxes | 68% |
| 17 / 25 tasks | 68% |
| 10 packed, unknown planned total | No invented percentage |
| £1,000 budget − £840 recorded spending | £160 |
| £650 quote − £150 deposit − £500 final payment | £0 outstanding |
| £820 − £650 quotations | £170 |
| £300 and €450 expenses | Separate GBP and EUR totals |
| 0.30 − 0.10 − 0.20 | Exactly 0.00 |

Financial arithmetic uses BigDecimal; floating point is used only for graphics/physical label geometry. Negative, scientific-notation and more-than-two-decimal amount input is rejected.

**NOT TESTED** — Full expense/quotation UI journeys, deposit/payment persistence, refunds, scope comparison, currency-specific decimal precision and localized decimal input. The app currently supports at most two decimal places. Do not infer full finance-workflow completion from arithmetic unit tests.
