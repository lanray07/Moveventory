# Localization provenance and review status

All 22 requested interface locale variants have generated resources. English regional variants can use the shared English fallback; other regional variants share drafts except selected terminology overrides. This is not a claim of complete regional editorial adaptation.

New drafts were produced locally using the MIT-licensed M2M100 418M model through CTranslate2. Conversion revision: `michaelfeil/ct2fast-m2m100_418M@06bd83294674f3737eb929e501aa5beafaa229d8`. Weights and tokenizer data are development dependencies in ignored `tmp/models/m2m100`; no model weights are shipped in the app. Only public interface copy was translated. No household records or paid translation requests were involved.

Sources: [original model](https://huggingface.co/facebook/m2m100_418M), [conversion metadata](https://huggingface.co/michaelfeil/ct2fast-m2m100_418M), [CTranslate2 documentation](https://opennmt.net/CTranslate2/guides/transformers.html).

Existing French, Spanish, German and Arabic drafts were preserved. Critical navigation terms were edited in `tools/localization-glossary.json`; Traditional Chinese uses OpenCC conversion. Exact positional placeholders are retained, with literal spans translated separately. This technique protects runtime formatting but can reduce grammatical quality around interpolated numbers. Whole-sentence countdown/box plurals in `tools/plural-editorial.json` replace fragmented drafts and include required quantity forms. `tools/string-editorial.json` adds selected European Portuguese, Canadian French, Japanese quotation/service and Hindi print/quotation terminology. Their linguistic correctness remains unapproved.

`coverage.json` measures 553 keys, exact placeholders, required plural quantities, duplicate keys and empty values. Every `human_reviewed` flag remains false. A PASS here means technical resource coverage, not fluent language, store approval or accessibility approval. Machine output can contain awkward or incorrect terminology. Obtain native-language review, including contextual screenshots and financial/privacy text, before launch.

Real Fire screenshots exercise runtime locale resolution, CJK/Indic/Arabic rendering and localized labels. The Indonesian legacy Android language-code fallback has its own runtime assertion. Screenshots use fictional fixture data and are validation artifacts, not approved store compositions.

Date/time fields accept local decimal digits while storing ISO dates and 24-hour times. Numeric entry handles Indian grouping and direction marks used with Arabic signed numbers. These are technical behaviors, not native-language certification. Premium screenshot compositions use Android Canvas/StaticLayout with real app captures, native complex-script shaping and explicit RTL direction. Both composed and native-only candidates remain subject to review.

Store-caption overrides live in tools/store-editorial.json. Listing generation synchronizes app-test screenshot headlines from the same draft fields, so a corrected caption is reproducible. See VISUAL_REVIEW_NOTES.md for sampled findings and remaining editorial review.

All nine store headlines for every variant now have explicit editorial overrides. Moving-quote/service terminology, branding, selected workflow labels, enquiry templates, confirmation copy and six-line supply lists are corrected at the resource source. validate_store_copy.py checks exact caption synchronization, selected resource/editorial agreement and known citation-terminology regressions without a translation model. These are engineering/editorial corrections, not native-language approval.
