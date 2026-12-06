# Financial validation

JVM tests cover decimal-exact subtraction, 68% progress, unknown-total handling, separate currency totals, quote differences, currency-specific precision and formatting (including JPY and KWD). Locale-aware entry accepts local digits and separators; financial repository calls validate currency precision.

Native operations tests persist quote payments/refunds, enforce net balances between zero and quote total, reject currency mismatch and distinguish idempotent repeats from conflicting IDs. Unknown item value remains absent rather than becoming an invented zero. Reports include private/value fields only when selected.

Full expense/quotation form journeys, all localized keyboards, comparable-service pricing and payment-history editing policy remain incomplete or untested. No real payments or purchases are taken.
