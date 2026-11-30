# NEXUS Model Strategy

**Status: design target; automatic routing is not implemented.**

## Goal

Keep NEXUS fully local and responsive on POCO F6. Model choice must not fragment the user's conversation history, saved knowledge, or agent skills.

## Model roles

| Role | Candidate | Intended workload | Status |
|---|---|---|---|
| Fast path | Qwen3-1.7B Q4_K_M GGUF | Short Russian chat, simple questions, command interpretation | Candidate; requires device test |
| Strong path | Qwen3.5-4B Q4_K_M GGUF | Longer answers, analysis, complex planning | Existing baseline; user reported a generation that did not finish within two minutes |

## Runtime rules

1. Load only one GGUF into native memory at a time.
2. Keep the model files side by side in app-private storage after a successful replacement; do not silently delete a working fallback.
3. Keep chat history, explicitly taught knowledge, and agent policy outside model-specific storage.
4. Start with explicit user-selectable model profiles. Automatic routing may be added only after the two models have comparable test results and a deterministic routing policy.
5. Never claim that a smaller model is faster or better on the POCO F6 until a real device benchmark records prompt-evaluation time, generation duration, output length, memory pressure, and thermal behavior.
6. Keep model downloads user-initiated. Do not bundle multi-gigabyte weights in the APK or commit GGUF files to Git.

## Acceptance tests

- Same Russian prompt set run on both models.
- Measure time to first complete answer, total duration, and tokens/second where native token counts are available.
- Verify common app aliases and simple commands.
- Verify refusal to invent device actions or facts.
- Verify no visible `<think>` blocks and no internal text in persisted chat history.
- Verify switching models does not erase the other GGUF or conversation data.
- Confirm the phone can return to the previous model after a failed import/load.

## Current implementation boundary

The current branch adds output filtering for `<think>` blocks and preserves prior GGUF files after replacement. It still loads one selected model at a time and does not automatically route requests between 1.7B and 4B. The user must import the Qwen3-1.7B GGUF and validate it on the phone before it can become the fast-path model.


## Work log — 2026-11-30

- Added chat-side filtering for complete and interrupted `<think>` blocks.
- Added JVM unit tests for the filter.
- Preserved prior model files after a successful replacement.
- PR #11 targets `main`; CI status is pending and must be checked before merging.
- No POCO F6 APK install or device benchmark has been performed for this change.
