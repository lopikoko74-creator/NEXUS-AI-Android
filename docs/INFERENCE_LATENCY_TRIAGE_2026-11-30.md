# NEXUS inference latency triage — 2026-11-30

## What was re-checked

Read the repository audit, open-source technical review, README, and the active PR #11 versions of:
- `NativeLlamaEngine.kt`
- `native-lib.cpp`
- `NexusChatActivity.kt`
- `NexusConversationContext.kt`

Also inspected the exact PR #7 patches for voice/privacy and the PR #10 patches for the watchdog change. No third-party source code was copied.

## Confirmed behavior in the inspected branch

1. **The chat path is synchronous from the UI's point of view.** Kotlin calls `nativeGenerate(...): String`; the native function accumulates the whole answer in a `std::string` and returns one JNI string. There is no token callback/queue and no progressive answer rendering in this path.
2. **The KV/context memory is cleared for every request.** `native-lib.cpp` calls `llama_memory_clear(llama_get_memory(g_context), true)` before prompt prefill. Therefore warm follow-up turns cannot reuse the previous conversation's KV state in the current implementation.
3. **Prompt evaluation is repeated.** The current JNI function formats a single user message with the GGUF template and tokenizes/evaluates the complete prompt for each call. The app builds recent chat context into that prompt, so the complete bounded transcript is re-evaluated.
4. **The watchdog is a safety bound, not a speed fix.** PR #10/PR #11 cap chat output at 160 tokens and request native cancellation after 60 seconds. This does not guarantee a response before the user's observed two-minute wait if the installed APK is not built from this exact branch/commit, and it does not improve tokens/second.
5. **Current metrics are insufficient.** Kotlin records prompt character count and total elapsed time, but the inspected path does not expose prompt token count, prefill duration, generated token count, generation duration, or tokens/second to the app diagnostics.
6. **Model compatibility/performance remains unproven.** Qwen3.5-4B-Q4_K_M was reported by the user as loaded, but no measured POCO F6 benchmark for this exact APK/model pair is present in the repository evidence.

## Engineering decision

Do not start by changing to a smaller model or blindly copying another project's runtime. Implement and measure the existing runtime in this order:

### P0-A — make the slow phase visible
- Add native monotonic timing around chat-template formatting/tokenization, prompt prefill, and token generation.
- Count prompt tokens and generated tokens.
- Return structured metrics alongside the response (or deliver a terminal metrics event) without logging prompt or output text.
- Surface these fields in the existing user-shareable diagnostics report.
- Add a repeatable benchmark mode for cold first request, warm follow-up, and longer history. Record exact model filename, quantization, app version/commit, device/Android build, context, thread count, and thermal state.

### P0-B — stream output
- Replace the one-shot JNI String return with a bounded native-to-Kotlin event channel.
- Every request gets a monotonically increasing generation ID. Events carry that ID and are ignored if stale.
- Emit token/text chunks, then exactly one terminal event (complete/cancelled/error) after all produced chunks have been drained.
- Define explicit queue capacity, backpressure/overflow behavior, consumer-close behavior, and UTF-8 token-fragment handling. Do not silently drop text.
- Keep the existing non-streaming method temporarily as a test fallback until parity is proven.

### P0-C — serialize lifecycle and cancellation
- Serialize generate/load/unload/shutdown operations against the same native context.
- Cancellation must remain callable without waiting for the operation mutex.
- Test cancel→next generate, cancel→unload, load during generation, repeated cancel, and consumer closing before terminal.
- Verify that a timed-out generation cannot continue consuming CPU or block the next request.

### P0-D — investigate KV reuse only after correctness
- Preserve the exact model chat-template semantics and message roles.
- Keep the stable system prefix byte-identical; append only newly added turns where the pinned llama.cpp API and context lifecycle safely permit.
- Add equivalence tests comparing full-prefill and incremental-prefill outputs/history formatting.
- Never reuse cache across model changes, template changes, failed generations, or context resets.

## Related prior work worth porting separately

PR #7 contains useful, reviewable voice/privacy changes not in PR #11's changed-file list:
- recognized speech and partial hypotheses are replaced with length-only diagnostic metadata;
- pending action confirmations survive Back/outside dismissal;
- partial speech finalization delay is reduced from 3,000 ms to 1,600 ms;
- Piper TTS returns success/failure so the system TTS fallback can run;
- AudioTrack write verifies the entire sample buffer was accepted.

These changes are not silently assumed to be present in PR #11. Port them as a separate, test-backed change after inspecting the full current files and dependencies.

## Explicit non-goals for this pass

- No claim that Qwen3-1.7B is faster on POCO F6 until benchmarked.
- No automatic model router until at least two model profiles have real device measurements.
- No copying of GPL, PolyForm Noncommercial, or unlicensed source.
- No merge of PR #11 and no release APK publication based only on documentation or old CI results.

## Acceptance criteria

A latency fix is complete only when:
1. Android unit tests and native build pass on the current head.
2. Cancellation/lifecycle race tests pass.
3. A fresh signed CI artifact is built from the exact tested commit.
4. The artifact is installed on POCO F6 and tested with the exact GGUF.
5. Diagnostics show prompt tokens, prefill ms, generated tokens, generation ms, tokens/sec, and cancellation latency without exposing private prompt/response text.
6. A warm follow-up benchmark demonstrates whether KV reuse or streaming changed perceived and measured latency.

## State at end of this review

This document records confirmed code-path findings and the implementation gate. It does not claim that streaming, KV reuse, instrumentation, device benchmarking, or PR #7 porting have been implemented.
