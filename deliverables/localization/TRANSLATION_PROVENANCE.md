# Localization provenance and review status

All 22 requested interface locale variants have generated resources. English regional variants can use the shared English fallback; other regional variants share drafts except selected terminology overrides. This is not a claim of complete regional editorial adaptation.

New drafts were produced locally using the MIT-licensed M2M100 418M model through CTranslate2. Conversion revision: `michaelfeil/ct2fast-m2m100_418M@06bd83294674f3737eb929e501aa5beafaa229d8`. Weights and tokenizer data are development dependencies in ignored `tmp/models/m2m100`; no model weights are shipped in the app. Only public interface copy was translated. No household records or paid translation requests were involved.

Sources: [original model](https://huggingface.co/facebook/m2m100_418M), [conversion metadata](https://huggingface.co/michaelfeil/ct2fast-m2m100_418M), [CTranslate2 documentation](https://opennmt.net/CTranslate2/guides/transformers.html).

Existing French, Spanish, German and Arabic drafts were preserved. Critical navigation terms were edited in `tools/localization-glossary.json`; Traditional Chinese uses OpenCC conversion. Exact positional placeholders are retained, with literal spans translated separately. This technique protects runtime formatting but can reduce grammatical quality around interpolated numbers. Plural categories exist, but their linguistic correctness remains unapproved.

`coverage.json` measures keys, placeholders and plural resource presence. Every `human_reviewed` flag remains false. A PASS here means technical resource coverage, not fluent language, store approval or accessibility approval. Machine output can contain awkward or incorrect terminology. Obtain native-language review, including contextual screenshots and financial/privacy text, before launch.

Real Fire screenshots exercise runtime locale resolution, CJK/Indic/Arabic rendering and localized labels. The Indonesian legacy Android language-code fallback has its own runtime assertion. Screenshots use fictional fixture data and are validation artifacts, not approved store compositions.
