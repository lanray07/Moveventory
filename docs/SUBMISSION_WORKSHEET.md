# Amazon draft submission worksheet — 7 December 2026

## Submitted 0.6.1 replacement

The receipt-specific refund fix is committed and verified with Amazon App Tester/live RVS Cloud Sandbox cancellation, eight production-configured Fire checks, and all four physically printed Epson A4 labels through the Fire camera. The signed 0.6.1/version code 7 candidate updates the existing production installation and passes startup/hash checks. See PURCHASE_PRINT_QA.md and deliverables/validation/verified-build-0.6.1.json. On 7 December 2026 the owner authorized replacement: the previous review was cancelled, the signed 0.6.1 APK replaced it, and Amazon Release Tracks confirmed version code 7 as Submitted, Released “-”. See deliverables/validation/amazon-production-submission-0.6.1.json. Approval and publication remain pending. Screenshots and saved forms below retain their original 0.6.0 provenance; the label renderer is unchanged.

## Current production update — app Submitted, IAP Approved

Cloudflare Workers Free was confirmed in the authenticated dashboard. The production verifier is deployed with encrypted secrets, disabled application logging/tracing and a 30-per-minute hashed-IP rate limit. Live signed inactive receipt verification and rate rejection passed. Production active purchases, LAT, refund/revocation and account switching remain unverified. App Tester/live RVS Cloud Sandbox purchase/restore/outage checks passed separately.

The signed production-configured 0.6.0 APK (version code 6) replaced the 0.5.0 binary in the live draft; Amazon displayed its filename and saved state. Updated reviewer instructions describe Premium purchase/restore and free limits. The export declaration is already checked in the loaded release and the owner has explicitly confirmed and authorized it. All 13 descriptions were updated with localized Premium disclosures; All 13 disclosures were verified after reload. All nine galleries were replaced with the production-configured build’s 81 composed screenshots and verified by matching their asset identifiers after reload. The Premium item was submitted using Submit to Test and Live; the returned In-App Items dashboard shows Approved, GBP 7.99, last submitted Dec 7, 2026. The app was then submitted through Submit for Review > 100% (Full Release) > Release to All Users. Amazon Release Tracks displays Moveventory-0.6.0-production.apk (Version Code - 6), status Submitted, Released “-”. This is submission confirmation, not app approval or publication.

GitHub CI run 47796359845 passed for source 152d83f. The production-configured Fire suite passed 69 declared cases with zero failures in 542.276 seconds. The signed release updated the existing production installation and launched successfully; installed SHA-256 matches the candidate. The real HTTPS/signature check passed on the device. The earlier evidence below is historical and does not establish the current build’s test or screenshot provenance.

## Historical draft preparation

The owner approved £7.99 lifetime Premium, Free download, one active project and 20 boxes free. Entitlement moveventory_premium_lifetime is saved at base GBP 7.99 with Amazon-converted marketplace prices and ten localized title/description drafts; no Submit IAP action occurred. The app's 0.6.0 purchase/restore/RVS/cache integration passes App Tester/live RVS Cloud Sandbox checks. Production hosting approval and protected server configuration remain outstanding.

User IDs and Device or other ID were changed to collected for App functionality in the live privacy questionnaire; both were reopened after reload and verified. Service-provider transfer exceptions remain applied. The owner confirmed the export declaration and authorized certification, but it has not yet been selected for this new candidate. The owner now authorizes submission after Premium billing is finished; the prior instruction to keep a draft is superseded by that conditional authorization.

The older signed 0.5.0 binary and its screenshots/reviewer notes remain in the console. They must be replaced after production configuration and signing of a verified 0.6.0. Offline listing drafts now disclose monetization; these revised descriptions have not yet been copied into the app listing. Historical saved-form evidence follows; it is not current-build submission approval.

The refreshed 0.6.0 Fire suite passes 68 declared cases with zero failures. All 198 native/premium feature candidates and 22 offline field packets were regenerated with current app/test-APK hashes, plus 22 Premium-dialog validation captures. The selected-language dialog defect found during testing is fixed. Cloudflare hosting preparation and real-runtime tests pass; plan confirmation and protected production configuration remain open. No refreshed asset or binary has yet replaced the old live-console draft.

Status: **saved in the live Amazon console; not submitted or published**. Browser access recovered. The owner supplied the public support email, which was entered without adding it to this public repository. Draft identifiers and the manual verification audit are in `deliverables/validation/amazon-console-draft.json`.

## Saved and checked after reload

- App title: `Moveventory - Moving Box Inventory`. Amazon rejected the en dash in the original new-app title; the ASCII hyphen was accepted.
- Category: the persisted selector shows Business > Organizers & Assistants. Earlier Productivity selections did not persist as the primary category; the creation selector showed this shared subcategory under both Business and Productivity.
- Support: https://github.com/lanray07/Moveventory/issues
- Privacy: https://github.com/lanray07/Moveventory/blob/codex/smart-finder-qr-labels/PRIVACY.md
- Descriptions: en-US, en-GB, en-AU, de-DE, es-ES, fr-FR, it-IT, ja-JP, nl-NL, pl-PL, pt-BR, pt-PT and sv-SE. Each has a title, short description, six-paragraph long description, five feature bullets and keywords. Ten non-English titles/descriptions/keyword sets were corrected before entry. The console normalizes keywords into individual terms.
- Tablet assets: en-US, en-GB, en-AU, de-DE, es-ES, fr-FR, it-IT, ja-JP and pt-BR. Each has two icons (512/114 px) and nine matching premium screenshots at 1920 × 1200. All nine galleries show Complete. Newly enabled locales initially copied English images; these were replaced with matching localized assets. No videos or Fire TV assets were added.
- All 13 descriptions and nine galleries were reread after reloading the page. Text fingerprints and gallery identifiers matched the preceding observations. This proves draft persistence, not Amazon review or language approval. The browser masks the support email; re-entering the supplied value left no pending Save action.
- Implemented languages selectable in general information were checked: Arabic, Chinese, Dutch, English, French, German, Hindi, Italian, Japanese, Korean, Polish, Portuguese and Spanish. Swedish, Turkish and Indonesian were not offered in that general language selector.
- All 13 rating questions are complete and were reread after fresh navigation. The seven supplied-content categories are None; academic/ads/gambling/location detection are No. Personal-information and user-generated-content questions are Yes for private records/media. Earlier partial rating selections had not persisted; the complete questionnaire now does.

## Actual locale and field limits

The description selector also offers en-IN and es-MX; exact matching prepared variants are unavailable, so those were left disabled. The image selector offers fewer locales than the description selector. Dutch, Polish, Portuguese (Portugal) and Swedish image locales were not offered; Amazon's default-image fallback applies. No different regional variant was silently substituted. Other prepared interface/store candidates remain offline.

The current console allows 1,200 characters for short descriptions, 4,000 for long descriptions, up to ten feature bullets, and 3–10 tablet screenshots including 1920 × 1200. Entered listings use five bullets. The generator retains its conservative 2,000-byte short-description check from Amazon documentation; actual drafts also fit the console character limit.

## Completed owner choices and privacy forms

The owner explicitly chose an adults-only (18+) audience and Free download. These settings were entered and confirmed after navigating away and returning. Other age groups remain unchecked. No publication date was set.

The user-data answer is Yes. All 39 detailed privacy rows were completed, saved with Save and Close, reopened after fresh navigation and individually checked. The console shows Saved for review. Collected types cover names, addresses, recorded purchase history/other financial information, photos, optional speech input, search history, private user-created content, files/documents and contacts. Each selected purpose is App functionality; advertising/analytics purposes are not selected. Transfer answers apply Amazon's documented exceptions for provider processing and user-initiated sharing. This does not claim data never leaves the device or certify policy compliance. The full mapping, rationale and official sources are in the console audit.

Account creation is No; data deletion is Yes, linked to the verified GitHub DELETE_DATA.md instructions. The in-app path is More > Privacy & your data > Delete all local records. Search controls are under More > Preferences > Clear search history. PRIVACY.md now explicitly describes locally saved searches. No private user records were deleted as part of filling these forms.

## Remaining release requirements

- The verified owner-signed 0.5.0 APK (version code 5) was uploaded on 7 December 2026 and retained after reload. Amazon preselected 12 Fire tablet entries, zero Fire TV and zero automotive entries. Defaults remain subject to actual-device validation; API/device exclusions were reported. DRM is No, retained after reload; Amazon warns that its SDK DRM integration is absent. No Fire TV or Vega compatibility is established.
- The export/import-compliance certification, including encryption-related requirements, remains unchecked for the authorized owner's assessment. No Submit for Review or publication action was taken.
- Revised testing instructions (1694 characters) persisted after binary upload and reload; docs/AMAZON_TESTING_INSTRUCTIONS.txt preserves the source. Export certification was cleared in the final live form, but reappeared checked after reload. Its unchecked state is not reliably persisted; owner review is required before submission. Publication date is blank; Submit for Review was not clicked.
- All-country distribution remains the draft default pending final market review; optional SKU remains blank. Purchasing/receipt verification still needs engineering and sandbox validation.
- Native-language, legal/privacy, trademark, commercial and broader device/provider reviews remain outstanding. Human-review and publication approval flags remain false.

## Reusable preparation

`python tools/prepare_submission.py` assembles 22 offline field packets with current APK/image hashes and matching premium/native paths. It never contacts Amazon. `PREPARED_OFFLINE` describes packet provenance, not whether someone has used that copy in a console; the separate manual audit records observed live state. Regeneration must not overwrite manual evidence or imply that forms have not been filled.

The public project website is https://github.com/lanray07/Moveventory. This setup page exposed a support website field, which uses GitHub Issues; no separate project-website field was present. Existing URL checks remain in `deliverables/validation/github-urls.json`.

The earlier draft-only instruction was superseded by the owner’s authorization to submit after finishing Premium billing. Consult the current update above for the latest state.
