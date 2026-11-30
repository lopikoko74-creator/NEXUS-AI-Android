# NEXUS AI — Open-source technical review (2026-11-30)

## Purpose
Review comparable public Android/on-device AI projects for reusable engineering patterns. This is a source review, not a claim that their features were independently tested on POCO F6. Do not copy source code until the exact file, upstream license, dependency licenses, and NEXUS distribution model are checked.

## Executive decision
Best references:
1. **PrismLocal** — native streaming/cancellation lifecycle, JNI producer-consumer protocol, memory/thermal governors, RAG/vector retrieval. Apache-2.0.
2. **Vesta** — KV-cache-friendly prompt construction, model/tool evaluation before implementation, offline system-action architecture, memory and document retrieval. MIT.
3. **Jarvis** — offline wake-word + streaming ASR, barge-in, echo handling, sentence-streamed TTS, real-engine voice tests. MIT.
4. **OffHand** — grammar-constrained structured action output, independent deterministic validation, safe fallback, durable outbox. No top-level license file was found; ideas only, no code copying.
5. **AiPaca** — robust model manager, resumable/checksummed downloads, foreground engine service, profiles and benchmark UX. GPL-3.0-or-later; do not transplant code unless NEXUS deliberately adopts compatible copyleft terms.
6. **Faraday** — fully offline voice-agent product flow and practical end-to-end demo. PolyForm Noncommercial 1.0.0; do not copy code into a commercial/distributable NEXUS product. Architecture can be studied.

## Repository-by-repository findings

### 1. PrismLocal
Repository: https://github.com/gthgomez/PrismLocal
License: Apache-2.0 — https://github.com/gthgomez/PrismLocal/blob/main/LICENSE

Useful engineering:
- JNI streams generated tokens through a pre-allocated carrier/ring buffer and Kotlin Flow, instead of waiting for one complete String.
- Native cancellation is checked between decode batches; the native engine has explicit generation state, generation IDs, produced/drained token accounting, and terminal-drain acknowledgement.
- The Android service observes memory pressure and thermal/battery state; it can throttle or pause inference under severe conditions.
- SHA-256 verified model storage and offline vector retrieval are separated from the UI.
- 16 KB ELF page alignment is treated as a release gate for Android 15/16.

NEXUS decision:
- **P0: adopt the streaming protocol concept** in the existing JNI engine. Do not copy the whole engine. Design a bounded producer-consumer queue with generation IDs, cancellation, overflow/backpressure policy, and a terminal event only after all produced tokens have been drained.
- **P0: add lifecycle race tests** for cancel → next generate, cancel → unload, load during generation, repeated cancel, and consumer closing before terminal.
- **P1: add lightweight MemoryGovernor/ThermalGovernor**. For POCO F6, first observe and log states; then reduce context/batch/max tokens or pause on severe thermal/memory pressure. Do not blindly copy thresholds tuned for other devices.
- **P1: inspect RAG design** before expanding NEXUS knowledge retrieval.
- **P1: add ELF 16 KB alignment validation** to release CI if not already present.

Caveat: PrismLocal's README says its demo/device evidence is pending and its current architecture has not been demonstrated on the NEXUS target phone. Treat its design as a reference, not a performance guarantee.

### 2. Vesta
Repository: https://github.com/RisorseArtificiali/vesta
License: MIT — https://github.com/RisorseArtificiali/vesta/blob/main/LICENSE

Useful engineering:
- Stable system prompt is kept byte-identical across turns; volatile time context is moved into each user message.
- History messages are reconstructed deterministically from stored timestamps.
- This preserves the longest common token prefix so llama.cpp can reuse KV cache rather than re-prefill the entire conversation.
- The project reports device-specific benchmark improvements after this prompt change; those numbers are not transferable to POCO F6.
- It validates model/tool-call accuracy against a prompt benchmark before building the surrounding automation.
- It separates conversational chat, memory, knowledge files, and system actions into independent layers.

NEXUS decision:
- **P0: investigate prompt/KV-cache reuse.** The current NEXUS slow response may be caused partly by full prompt re-evaluation on each turn. Inspect the current native context lifecycle and chat-template rendering. Keep the system prefix stable, avoid volatile values in the middle of the prefix, and append only new turn content where the existing llama.cpp context permits.
- **P0: create a repeatable inference benchmark** that measures prompt-eval time separately from generation time. Compare cold start, first turn, warm follow-up, and long-history turns on POCO F6.
- **P1: add an action-accuracy evaluation corpus** in Russian before enabling more device actions.
- **P1: keep RAG and personal memory modular** so disabling either does not break chat.

Do not copy Vesta's React Native/Expo architecture into NEXUS: NEXUS is already native Kotlin/JNI, and a framework migration would add risk without solving the present latency problem.

### 3. Jarvis (judejulius)
Repository: https://github.com/judejulius/jarvis
License: MIT — https://github.com/judejulius/jarvis/blob/master/LICENSE

Useful engineering:
- sherpa-onnx offline keyword spotting for wake-word detection.
- Streaming Zipformer ASR, continuous follow-up turns, and barge-in while TTS is speaking.
- Kokoro sentence/clause streaming to reduce perceived silence.
- Echo cancellation / own-voice suppression so the assistant does not react to its own speech.
- Real-engine voice tests with generated speech and simulated microphone input; tests check wake word, transcript, interruption and follow-up behavior.

NEXUS decision:
- **P1: use sherpa-onnx as the primary candidate** for reliable offline wake-word and streaming ASR evaluation; compare with the current voice implementation before choosing.
- **P1: design voice as a state machine** (idle/listening/thinking/speaking/interrupted/error), not a chain of unrelated callbacks.
- **P1: implement barge-in and echo-safe interruption** only after streaming inference is stable.
- **P1: add deterministic voice tests** using synthetic speech and recorded fixtures, including Russian wake phrase, quiet speech, noise, false activation, own-TTS echo, and user interruption.
- **P2: sentence-streaming TTS** after model token streaming exists.

Jarvis supports Accessibility-driven phone control. NEXUS should keep its own allow-listed action dispatcher and explicit confirmation policy; do not copy broad screen-control behavior without a separate threat model and user-visible permission design.

### 4. OffHand
Repository: https://github.com/MRDarshan7/OffHand

Useful engineering:
- GBNF grammar-constrained JSON output for small local models.
- LLM output is only a draft; deterministic code independently validates recipients, dates and business rules.
- Unsupported or ambiguous requests degrade to a safe note instead of guessing.
- An explicit editable confirmation card gates irreversible actions.
- WorkManager outbox makes queued network actions durable and retryable.

NEXUS decision:
- **P0: adopt constrained output + independent validation** for NEXUS actions. Never let a model-generated JSON object execute directly.
- **P1: test llama.cpp GBNF/schema-constrained decoding** against Qwen3-1.7B and Qwen3.5-4B using a Russian action dataset.
- **P1: use deterministic resolvers** for app names, contacts, dates and parameter validation; the LLM proposes, application code decides.
- **P2: add a durable outbox** only for actions that genuinely need retry after network restoration.

License note: no top-level LICENSE or LICENSE.md was found in the repository during this review. Do not copy its code unless the owner publishes a license or grants written permission.

### 5. AiPaca
Repository: https://github.com/dojekon/AIPaca
License: GPL-3.0-or-later — https://github.com/dojekon/AIPaca/blob/main/LICENSE

Useful engineering:
- llama-server managed as a foreground service with health checks and a Stop action.
- Real-time engine logs and server-side tokens-per-second timings.
- Resumable multi-connection downloads, part tracking, SHA-256 verification and Wi-Fi-only options.
- Hardware launch profiles and benchmark history.
- Automatic CPU fallback when an accelerator profile fails.

NEXUS decision:
- **P1: copy the product pattern, not the server architecture**: engine health state, explicit Stop control, accurate TPS/prompt timing, model download integrity and profile-based configuration.
- **P1: add resumable, checksum-verified model import/download** if current model import lacks equivalent guarantees.
- **P2: consider an optional localhost API only if it serves a concrete NEXUS integration use case.** A separate server process may add memory/process overhead on the target phone.
- Do not copy GPL source into NEXUS unless the project intentionally accepts GPL obligations and verifies the licensing of the combined distribution.

### 6. Faraday
Repository: https://github.com/battlesbudz/Faraday
License: PolyForm Noncommercial 1.0.0 — https://github.com/battlesbudz/Faraday/blob/main/LICENSE.md

Useful to study:
- A complete on-device voice loop: wake word → ASR → local LLM → TTS.
- Long-term memory and tool calling in an offline-first design.
- Full-duplex audio and interruption are demonstrated as user-facing behavior.

NEXUS decision:
- Use as a product-level acceptance-test reference, not a source-code donor.
- Its README recommends 12 GB RAM and its performance claims are measured on a different flagship device; it is not evidence that the same stack will fit POCO F6.
- Noncommercial license means no code copying into a product that may later be commercialized.

## NEXUS-specific implementation order

### P0 — fix response latency first
1. Add timing fields: queue wait, prompt tokenization, prompt evaluation, generation, tokens/sec, generated token count, cancellation latency.
2. Implement token streaming from native engine to Kotlin/UI using a bounded queue and generation IDs.
3. Verify that cancellation stops native work and that the next request cannot race with a previous generation.
4. Benchmark stable-prefix/KV-cache reuse. Do not change prompt layout until tests prove the same semantics and correct conversation history.
5. Add a low-RAM/thermal policy that degrades gracefully instead of allowing unbounded inference.

### P1 — make local actions reliable
1. Define a strict JSON schema / GBNF grammar for action proposals.
2. Parse into typed Kotlin data classes; reject unknown tool names and unknown fields.
3. Validate all values in deterministic code.
4. Present an editable confirmation step for sensitive or irreversible actions.
5. Add a Russian tool-call evaluation dataset and report accuracy, invalid JSON rate, false-positive action rate and fallback rate.

### P1 — make voice reliable
1. Evaluate sherpa-onnx wake-word and streaming ASR against the current NEXUS voice pipeline.
2. Add voice state machine and foreground-service lifecycle handling.
3. Add echo cancellation and barge-in.
4. Stream TTS by sentence only after LLM streaming works.
5. Keep diagnostics metadata-only; never log transcripts, prompts or raw model output.

### P2 — broaden capabilities
- Local document RAG with source citations and explicit provenance.
- Model manager with resumable downloads, SHA-256 verification and per-device profiles.
- Optional localhost API for controlled integrations.
- Durable action outbox where retry semantics are safe.

## Licensing and reuse policy

The NEXUS repository did not expose a top-level LICENSE file during this review. Until its intended license is explicitly chosen, treat NEXUS source as all-rights-reserved and do not assume third-party code can be mixed into it.

- Apache-2.0 (PrismLocal): generally permits reuse with license/NOTICE and attribution obligations; preserve notices and inspect bundled dependencies.
- MIT (Vesta, Jarvis): generally permits reuse with copyright and license notice preservation.
- GPL-3.0-or-later (AiPaca): copyleft obligations can affect distribution of combined/derivative works; avoid direct code transplant without an explicit licensing decision.
- PolyForm Noncommercial 1.0.0 (Faraday): not suitable for commercial use; do not copy code into a potentially commercial NEXUS.
- OffHand: no repository-level license found; ideas and public descriptions can inform independent implementation, but source code must not be copied without permission.

This is an engineering triage, not legal advice. Before importing any third-party source file, inspect its exact path-level license/headers and all transitive dependency notices.

## Acceptance gates before a feature is called done
- Unit tests pass.
- Android debug/release build passes.
- Native/JNI concurrency and cancellation tests pass where relevant.
- Device test is run on POCO F6 (Android 16) and the exact model/quant is recorded.
- Performance is measured, not estimated.
- Privacy report contains no transcript, prompt, model output, token, or private path.
- Documentation states exactly what was tested and what remains unverified.
