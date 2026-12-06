# Amazon draft submission worksheet — 6 December 2026

Status: **saved in the live Amazon console; not submitted or published**. Browser access recovered. The owner supplied the public support email, which was entered without adding it to this public repository. Draft identifiers and the manual verification audit are in `deliverables/validation/amazon-console-draft.json`.

## Saved and checked after reload

- App title: `Moveventory - Moving Box Inventory`. Amazon rejected the en dash in the original new-app title; the ASCII hyphen was accepted.
- Category: Productivity > Organizers & Assistants.
- Support: https://github.com/lanray07/Moveventory/issues
- Privacy: https://github.com/lanray07/Moveventory/blob/codex/smart-finder-qr-labels/PRIVACY.md
- Descriptions: en-US, en-GB, en-AU, de-DE, es-ES, fr-FR, it-IT, ja-JP, nl-NL, pl-PL, pt-BR, pt-PT and sv-SE. Each has a title, short description, six-paragraph long description, five feature bullets and keywords. Ten non-English titles/descriptions/keyword sets were corrected before entry. The console normalizes keywords into individual terms.
- Tablet assets: en-US, en-GB, en-AU, de-DE, es-ES, fr-FR, it-IT, ja-JP and pt-BR. Each has two icons (512/114 px) and nine matching premium screenshots at 1920 × 1200. All nine galleries show Complete. Newly enabled locales initially copied English images; these were replaced with matching localized assets. No videos or Fire TV assets were added.
- All 13 descriptions and nine galleries were reread after reloading the page. Text fingerprints and gallery identifiers matched the preceding observations. This proves draft persistence, not Amazon review or language approval. The browser masks the support email; re-entering the supplied value left no pending Save action.
- Implemented languages selectable in general information were checked: Arabic, Chinese, Dutch, English, French, German, Hindi, Italian, Japanese, Korean, Polish, Portuguese and Spanish. Swedish, Turkish and Indonesian were not offered in that general language selector.
- Eleven rating answers were entered from current application behavior: no supplied violence/cartoon violence/drug references/nudity/sexual content/intolerance/profanity; not an academic app; no ads, gambling or location-detection services. The console still reports two unanswered rating fields.

## Actual locale and field limits

The description selector also offers en-IN and es-MX; exact matching prepared variants are unavailable, so those were left disabled. The image selector offers fewer locales than the description selector. Dutch, Polish, Portuguese (Portugal) and Swedish image locales were not offered; Amazon's default-image fallback applies. No different regional variant was silently substituted. Other prepared interface/store candidates remain offline.

The current console allows 1,200 characters for short descriptions, 4,000 for long descriptions, up to ten feature bullets, and 3–10 tablet screenshots including 1920 × 1200. Entered listings use five bullets. The generator retains its conservative 2,000-byte short-description check from Amazon documentation; actual drafts also fit the console character limit.

## Remaining owner and release decisions

- Pricing and distribution: the new draft defaults to Free and all countries/regions. These were not changed into approved commercial decisions. Optional SKU remains blank. Purchasing/receipt verification still requires engineering and sandbox validation.
- Target audience: restricted-age default remains, with no age groups selected. The owner must decide intended audience; this differs from the content rating.
- Rating questions left blank: “Account creation or other personal information collected?” and “User Generated Content or User to User Communication”. Private household records and optional user media require interpretation under Amazon's definitions despite the absence of account creation or built-in social communication.
- User data privacy: “Does your app collect user data or transfer user data to third parties?” remains unanswered. No app INTERNET permission does not settle this: users can store names/addresses/media, use external speech services, and request exports/viewers.
- Owner-signed production APK and release creation remain pending. Debug and unsigned APKs were not uploaded. No Fire TV or Vega compatibility is established.
- Native-language, legal/privacy, trademark, commercial and broader device/provider reviews remain outstanding. No human-review or publication approval flags were set.

## Reusable preparation

`python tools/prepare_submission.py` assembles 22 offline field packets with current APK/image hashes and matching premium/native paths. It never contacts Amazon. `PREPARED_OFFLINE` describes packet provenance, not whether someone has used that copy in a console; the separate manual audit records observed live state. Regeneration must not overwrite manual evidence or imply that forms have not been filled.

The public project website is https://github.com/lanray07/Moveventory. This setup page exposed a support website field, which uses GitHub Issues; no separate project-website field was present. Existing URL checks remain in `deliverables/validation/github-urls.json`.

Resume the existing draft, resolve pending declarations and commercial settings, then prepare the owner-signed release. Final submission/publication remains a separate authorized action.
