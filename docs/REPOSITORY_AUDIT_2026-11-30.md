# NEXUS repository audit — 2026-11-30

## Scope and source of truth

This audit compares `main` with the active development branches and reviews the current PR file sets, key Kotlin/JNI paths, model strategy, diagnostics, voice hardening, and CI artifacts.

- Default branch: `main`.
- Audited integration branch: `fix/think-filter-and-hybrid-model-plan` (PR #11).
- PR #11 is 85 commits ahead of `main`, with no commits behind at audit time. This is a large accumulated change set, not a small isolated patch.
- The APK diagnostic supplied by the user reports version 0.5.283 and automatic model loading. The `main` README describes manual model loading, while the PR #11 chat implementation restores the saved app-private model automatically. Treat the APK, `main`, and PR #11 as distinct states until the installed build is matched to a commit.

## Verified CI evidence

For the PR #11 branch, the following GitHub Actions jobs were inspected directly:

- Android assemble workflow run `46486603071`: job `assemble` completed successfully; unit tests, signed release APK assembly, upload and checksum steps succeeded.
- NEXUS validation workflow run `46486603085`: job `android` completed successfully; unit tests and debug APK assembly succeeded.
- Run `46486603071` produced artifact `nexus-ai-release-signed`, 27,443,239 bytes, SHA-256 `1683c651159ca485c34bd3750800a84415622affff1e49059f54c6c67c5216ff`.
- These are CI results only. The artifact is not a GitHub Release and has not been installed or benchmarked on POCO F6 in this audit.

## Keep — useful product work

1. **Local GGUF runtime and storage** — keep the llama.cpp/JNI engine, streaming GGUF import, file validation, progress reporting, and private app storage.
2. **Transactional model replacement** — keep the old model until the new one loads successfully; restore the old model after a failed load.
3. **Local chat, conversation context and knowledge retrieval** — keep them; they support the personal-assistant product and do not require cloud inference.
4. **Typed action planner and fail-closed policy** — keep the allow-listed action model and explicit confirmation for taps/text entry. Do not weaken confirmation to improve apparent autonomy.
5. **Privacy-preserving diagnostics** — keep the report button and metadata-only voice diagnostics. Do not log recognized speech, prompts, model output, bearer tokens, or private paths.
6. **Human-readable failure explanations** — keep them, but distinguish confirmed causes from hypotheses.
7. **Response sanitizer** — keep as a presentation safety layer. It currently handles complete and unfinished `<think>` tags; it is not a universal parser for every model's private/control tokens.
8. **Inference watchdog** — keep as a safety net. It requests native cancellation after 60 seconds; it does not make inference faster and must not be presented as a performance fix.
9. **NEXUS CONTROL PC dashboard** — keep as a separate subproject under `nexus-control/`; it should not be coupled to Android chat or given unrestricted access.

## Keep, but separate from the production path

### From-scratch training prototype

Keep `training/nexus_model.py`, `training/nexus_tokenizer.py`, and `training/train_nexus.py` because the project explicitly includes long-term research into training NEXUS weights from scratch.

However, these files currently define a small randomly initialized byte-level Transformer training experiment. They do not provide a competitive assistant model, pretrained language capability, GGUF export, Android runtime integration, or a validated training corpus/evaluation pipeline. They must be labelled experimental and must not be described as the current intelligence behind the Android app.

### NEXUS Local Bridge / Agensi

Keep the Local Bridge and Agensi skill as an optional integration track, not a dependency of the phone assistant. The bridge is designed for an explicitly started, authenticated loopback service and USB ADB forwarding. The skill itself states that it must not be installed/sold as a working integration until a matching Android build and end-to-end tests exist.

## Integrate from earlier branches after review

PR #7 / branch `nexus/hardening-privacy-jarvis` contains useful changes that are not included in PR #11's current diff:

- redact recognized speech and partial hypotheses from diagnostics;
- preserve pending action confirmation when the dialog is dismissed by Back/outside tap;
- shorten partial speech finalization delay from 3.0s to 1.6s;
- use offline Piper voice for main chat with system TTS fallback;
- verify the full AudioTrack sample buffer was accepted.

These changes should be ported into the integration branch with tests and a fresh CI run. They are not yet claimed as part of PR #11.

## Removed / corrected during this audit

- Removed the unused `ModelStorage.removeOtherModels()` helper. It could delete every GGUF except the selected one, conflicting with the required rollback/fallback behavior. The audited chat flow does not call it.
- Corrected the PR #11 README: old GGUF copies are retained as fallback; automatic cleanup is not performed.

## Outstanding engineering risks and next steps

1. **No streaming response UI.** The current chat waits for the full native generation result. Add a token/chunk callback or native queue and show the answer progressively.
2. **No model router.** Qwen3-1.7B is a candidate only. First add explicit model profiles and benchmark both models on POCO F6; only then implement deterministic routing.
3. **No device performance evidence.** Record prompt tokens, prompt-evaluation time, generated token count, generation time, tokens/second, memory pressure and thermal state. Never infer speed from parameter count alone.
4. **Cancellation concurrency.** The JNI cancellation flag is atomic and can be set without taking the native mutex, which is the correct direction for interrupting a blocking call. Still add tests proving cancellation completes before another generation/load/unload touches the same context; serialize all model operations at the Kotlin layer.
5. **Prompt/context budget.** Validate actual token counts, not only character counts. Keep headroom for chat template and generated tokens.
6. **Sanitizer coverage.** Add tests for Qwen control tokens, malformed/nested tags, empty-after-filter output, and history persistence. Never expose raw reasoning while attempting recovery.
7. **Model compatibility.** Confirm the exact Qwen3-1.7B GGUF architecture and chat template against the pinned llama.cpp revision before recommending it as a supported model.
8. **Release/update safety.** Preserve the permanent signing key, package ID and monotonic versionCode; a CI artifact is not a published release and not proof of an installable in-place update.

## Audit decision

Do not merge PR #11 solely because CI passes. It is the strongest current integration candidate and its CI is green, but its 85-commit accumulated diff must be reviewed as a whole and then validated on the target POCO F6. Keep the existing working APK/model untouched until a signed, compatible update has been installed and smoke-tested.

## Post-audit repository state

- The audit branch now contains four additional commits for the unsafe-helper removal, corrected model-retention documentation, this audit report, and the training-experiment boundary.
- PR #11 is a large accumulated change set (more than 90 commits ahead of `main`, with 29 changed files at the latest comparison).
- The successful CI evidence above is for commit `5491964db15506b1d691552dea9af37605b7caa2`, before these four post-audit commits. No workflow run or combined status is currently reported for the latest branch head; rerun CI before merge. PR #11 remains draft. GitHub mergeability has fluctuated between checks (`true` and `false`); the latest check after updating PR metadata reports `mergeable: false`. Treat the PR as not ready. Fresh CI and target-device tests are still required.
- PR #10 and the integration branch have divergent commit histories (the compare reports 17 commits ahead and 4 behind when comparing the timeout branch to this branch). Do not close PR #10 or assume commit-level equivalence until the four missing commits are inspected. The 60-second timeout implementation is present in the integration branch, but the branch ancestry is not a substitute for reviewing the delta.


## Follow-up latency inspection (2026-11-30 23:56 local)

- Re-read this audit and the open-source review before continuing, then inspected the current PR #11 implementations of `NativeLlamaEngine.kt`, `native-lib.cpp`, `NexusChatActivity.kt`, and `NexusConversationContext.kt`.
- Confirmed that the chat JNI API returns a single complete String, the native path accumulates the whole answer before returning, and the UI has no progressive token stream.
- Confirmed that native inference clears llama.cpp memory before every prompt and re-evaluates the complete rendered prompt; current warm turns do not reuse KV state.
- Current app diagnostics include prompt character count and total duration but do not expose prompt token count, prefill duration, generated token count, generation duration, or tokens/sec.
- Inspected exact PR #7 patches: metadata-only speech diagnostics, confirmation persistence on dialog dismissal, 1.6-second partial finalization, Piper TTS fallback, and full AudioTrack buffer verification are real changes but are not in PR #11's changed-file set.
- Added the detailed, acceptance-gated implementation plan in [INFERENCE_LATENCY_TRIAGE_2026-11-30.md](INFERENCE_LATENCY_TRIAGE_2026-11-30.md). The new document was fetched back from GitHub to verify persistence.
- Commit `5673ad28de49bd024454dcdac40337a6f5e75189` contains that triage document. No workflow run was returned for this commit at inspection time. PR #11 description was updated to link the new report; PR remains draft and must not be merged on this evidence.
- No application source code was changed in this follow-up. No APK, device benchmark, or cancellation test is claimed.


## Native inference metrics implementation (2026-11-30 23:59 local)

- Added native monotonic timing around prompt prefill and token generation in `app/src/main/cpp/native-lib.cpp`; stores prompt-token count, prefill milliseconds, generated-token count, and generation milliseconds in atomic fields.
- Added JNI `nativeGetLastMetrics()` and Kotlin consumption in `NativeLlamaEngine.generate()`; appends only numeric timing metadata to the private diagnostic journal, including derived tokens/second. No prompt or response text is included in this metrics event.
- Commits: `7b8447cb823830d5635483a330c74d3e8bbbffe3` (native instrumentation), `a56b1904ebfa5f0c28777db2dd95fa26886648a6` (Kotlin diagnostics integration).
- Both modified source files were fetched back from GitHub and checked for the expected JNI/diagnostic symbols.
- GitHub Actions was triggered automatically by the PR update. Android CI run `46490319294` and validation run `46490319266` were observed as pending/queued at the time of this note. Build outcome and APK artifact are not yet confirmed.
- The instrumentation is not a streaming implementation and does not itself make inference faster. It provides the measurements needed to identify prefill versus generation bottlenecks. POCO F6 device verification remains outstanding.


## CI build verification — 2026-11-30

- Android CI run [46490368117](https://github.com/lopikoko74-creator/NEXUS-AI-Android/actions/runs/46490368117) completed with conclusion `success` for PR merge-test commit `db79c8be97b0df085c844eaf865137f925a272ac` (PR head `7288777796e5be8249a54c06dab58ed40f7b4bc2` merged into base `fb3d8f96a04d42d465642f412dcac7e1049ced9c`).
- Validation run [46490368111](https://github.com/lopikoko74-creator/NEXUS-AI-Android/actions/runs/46490368111) also completed successfully. Android CI reports unit tests, signed release assemble, artifact upload and checksum steps as successful.
- Artifact `nexus-ai-release-signed` (ID `15412661980`) contains `app-release.apk` (83,427,829 bytes). Artifact ZIP SHA-256: `e044a90e55af376d57e04ac05c79c2910fc2a9b7db7dd1fdae5540887f8e9a68`; extracted APK SHA-256: `5337981e27e309c32ffc29911e13a6dc7dea041ae54cef2f06a45a82ce20d045`.
- APK was extracted from the downloaded Actions artifact and inspected: package contains arm64-v8a native libraries including `libnexus-llama.so`, plus app DEX and Android manifest. Workflow's signed-release assemble and signed APK upload steps succeeded. The APK has not been installed or exercised on a POCO F6; no device inference/upgrade/signature-compatibility test is claimed.
- This is a PR validation artifact built from GitHub's synthetic merge commit, not a published GitHub Release. Do not mark PR #11 merged or treat device acceptance as complete.
