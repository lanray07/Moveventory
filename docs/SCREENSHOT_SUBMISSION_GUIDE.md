# Localized screenshot handover

The submission task must use screenshots from the verified build and the locale selected in that form. Do not upload assets for a different language or claim unsupported speech, purchases, physical printing or device compatibility.

## Candidate sets

- `deliverables/store-assets/Moveventory-Premium-Screenshot-Candidates.zip`: nine composed scenes per locale, rendered by Android Canvas/StaticLayout from genuine localized UI. Only system chrome is cropped; app content is preserved. Untouched native captures remain available. Captions use native fonts, complex-script shaping and explicit Arabic RTL direction. Each manifest entry links the source capture and APK hash.
- `deliverables/store-assets/Moveventory-Fire-listing-drafts.zip`: native app-only Fire captures, localized listing drafts and square store icons. Keep these as alternatives for screenshot fields that require app-only stills.
- `deliverables/store-assets/premium-review`: locale contact sheets for composition/copy review. These contact sheets are not screenshot uploads.

The nine scenes show the command centre, Finder, contents, QR label preview, rooms, tasks, trip reconciliation, budget and recorded quotations. For eight slots, prioritize Finder and QR labels and omit the less relevant alternate. If a form permits nine, the complete set fits the documented tablet screenshot count. A successful voice-engine screenshot remains unavailable; do not manufacture one from an unsupported device.

The Fire exports are opaque 1920 × 1200 PNGs. Portrait emulator captures are separate validation evidence. All household records, amounts and company labels shown in the captures are fictional test fixtures; the installed app does not ship those records.

## Before filling a submission form

1. Confirm the intended store, device family, approved listing locale and current requirements in the account.
2. Read deliverables/localization/VISUAL_REVIEW_NOTES.md for known draft terminology issues, then review the matching locale contact sheet at full resolution. Check headline grammar, app text, glyphs/RTL, clipping and readability. Machine-drafted copy is not human-approved.
3. Select the composed set only when it is appropriate for the actual field and has passed review; otherwise use its native-only alternative. Preserve the source-to-export manifest.
4. Match the metadata locale and screenshot order. Do not silently substitute another regional variant.
5. Verify that the submitted binary matches the screens. Production signing, purchasing, privacy/support details and submission authorization are separate gates.

As checked on 6 December 2026, Amazon's tablet guidance permits 3–10 screenshots and lists 1920 × 1200 among supported sizes. It asks for scenes from the app, correct device experience and dummy personal information. Account-specific acceptance is still subject to review. [Amazon image asset guidelines](https://developer.amazon.com/docs/app-submission/add-store-listing-information).

No packaging script fills, saves or submits an Amazon form. GitHub authorization does not by itself authorize store publication or account changes.

Use `tools/prepare_submission.py` to assemble localized field packets after refreshing verified captures. It rejects stale APK/image links, maps the matching premium candidate and native alternative for each scene, and checks description limits. `SUBMISSION_WORKSHEET.md` and the separate manual console audit record live draft entry and reload verification; generated JSON alone is not evidence of saved console fields. Contents-search headlines now describe the actual lookup action, and label headlines avoid suggesting that visible box labels contain no information.
