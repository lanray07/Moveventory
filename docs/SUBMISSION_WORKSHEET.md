# Amazon draft submission worksheet — 6 December 2026

Status: **not entered in the live console**. Browser and Windows-control runtimes failed before opening a page, including after resets, with: “failed to write kernel assets: The system cannot find the path specified. (os error 3)”. No form values or files were submitted. This worksheet is a preparation artifact, not evidence of a saved Amazon draft.

## Listing fields and localized images

Run `python tools/prepare_submission.py` after successful current-build Fire captures and screenshot packaging. It produces one `deliverables/store-assets/submission-fields/<locale>.json` per draft variant. Each packet contains display title, short/long descriptions, five feature bullets, keywords and nine screenshot paths in the recommended order. Matching premium compositions are preferred candidates for review; native app-only alternatives are included. The tool checks text limits and matches image/source/APK hashes, rejecting stale assets. It never calls Amazon.

The 22 interface/listing candidates are not proof that all 22 variants are offered in this account's locale selector. Match the exact actual locale; do not substitute another language or regional variant silently. All human-review and submission-approval flags remain false.

[Amazon listing documentation](https://developer.amazon.com/docs/app-submission/add-store-listing-information) specifies a short description limit of 2,000 bytes, a long description limit of 4,000 characters, plain text fields, and three to five product feature bullets. The tablet image section lists 114/512-pixel transparent PNG icons and 3–10 screenshots; 1920 × 1200 is among the supported screenshot sizes. Current account fields must still be checked.

## General, commercial and release fields

Use Moveventory as the internal app name. The display title is in each localized packet. Productivity is a category recommendation pending the actual selector. The source package is `com.moveventory.app`; debug builds use `.debug`. The intended experience is Fire tablet touch navigation. No Fire TV or Vega compatibility is established.

The repository is public and GitHub Issues is enabled. Use https://github.com/lanray07/Moveventory for the project website, https://github.com/lanray07/Moveventory/issues for support, and https://github.com/lanray07/Moveventory/blob/codex/smart-finder-qr-labels/PRIVACY.md for the development privacy notice. All three URLs were verified anonymously with HTTP 200 after source commit 71b0f11 was pushed; the privacy title/version are present in the public response. This follows the owner’s instruction to use GitHub URLs. Support email, approved pricing/SKU, distribution countries and owner-signed release remain unresolved. Never enter a placeholder email, unverified URL, hypothetical price, debug APK or unsigned release as a production submission. Purchasing/receipt verification still requires engineering and sandbox validation.

## Policy questions require the actual wording

Evidence available for review: no mandatory account, no app INTERNET permission, no ads/analytics SDK, no location permission or live location tracking, and no built-in social communication. Users can store household names/addresses/notes/photos/documents locally. Attachments and password backups are encrypted; the Room database is not separately encrypted. User-requested exports/viewers and the external device speech service may transfer data outside the app. Do not infer “no user data” merely from the absent INTERNET permission.

The [Amazon policy/privacy questionnaire](https://developer.amazon.com/docs/app-submission/add-policy-and-compliance-details) controls the final declarations. Map each live question to source behavior and the completed privacy policy; do not auto-answer legal, age/audience, third-party rights or data-transfer declarations from this worksheet. Draft source contains no supplied violence, gambling, sexual content or ads, but local user-entered text and media need to be considered against the exact questionnaire wording.

## Resume live entry

Restore the Codex browser tools, inspect the Amazon app list and open any existing Moveventory draft, and use the current verified-build packets. Fill supported factual draft fields and matching reviewed assets. Leave unresolved declarations blank and record the exact missing information. The release remains blocked; final publication is a separate action.
