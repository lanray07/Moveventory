# Voice and local assistance

- **PASS** — Runtime recognition capability checks report no service on both tested configurations. The actual unavailable-service dialog closes into working typed search; no microphone request is made when the service is absent.
- **NOT TESTED** — Successful speech recognition, accent/language handling, offline speech and spoken TTS output. The app implements push-to-talk transcript review and user-initiated opt-in readout, with lifecycle cancellation and errors handled. Availability depends on installed device services.
- **NOT TESTED** — Expanded voice commands that add records or change statuses are not implemented. No background listening or audio recording storage is implemented.
- **NOT TESTED** — The room-based editable packing-task template exists but lacks comprehensive user-journey tests. Additional inventory summaries, structured natural-language record entry, moving-plan scheduling and quotation explanations are not complete.
- **BLOCKED** — No optional remote AI provider/backend is configured. No API keys are embedded, no private household data is uploaded, and no remote inference is represented as connected.

No supported speech-language matrix is advertised. Interface language coverage and speech-engine support are separate. Neither a translated UI nor a detected TTS service proves a particular spoken language works.
