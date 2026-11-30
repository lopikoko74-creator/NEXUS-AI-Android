# NEXUS Self-Diagnostics & Self-Explanation

## Product rule

NEXUS must explain failures in ordinary Russian, not expose a raw error code as the whole answer. It must distinguish verified facts from possible causes. If the cause is unknown, it must say so instead of inventing an explanation. It must never claim an action succeeded unless the executor confirms success.

## User-facing report

Each report should explain:
1. What NEXUS was trying to do.
2. What exactly did not work.
3. What is known and what is only a possible cause.
4. Concrete steps that may fix the problem.
5. Whether a safe retry is available.
6. Optional technical details for troubleshooting.

## Failure lifecycle

`DETECTED -> EXPLAINED -> RESOLVED` or `DETECTED -> EXPLAINED -> UNRESOLVED`.

A report is not automatically a learning example. A proposed fix remains an unverified hypothesis until the user or a trusted verification step confirms that it worked.

## Memory is not weight training

- **Memory** stores incidents, user-approved notes, and confirmed solutions for later retrieval. It does not change neural-network weights.
- **Training** consumes reviewed examples in a separate controlled run. It must be evaluated, versioned, checkpointed, and reversible.
- Raw exceptions and unverified chat messages must never directly rewrite model weights.

## Safety and privacy

- Keep logs on-device by default; never upload private logs automatically.
- Redact secrets, tokens, personal paths, device identifiers, and message contents from diagnostic exports.
- Never run arbitrary shell commands or destructive fixes suggested by a model.
- Ask before changing settings, deleting data, installing software, or performing external actions.
- Retry only bounded safe operations.
- Preserve technical codes for debugging, but do not make users interpret them.

## Initial code foundation

- `NexusDiagnostics.kt` is the existing bounded on-device technical journal.
- `NexusFailureExplainer.kt` maps known failure categories to clear Russian explanations and actionable next steps.
- `NexusLearningGate` rejects unresolved incidents and only creates a training-example object after a resolution is marked verified.

## Remaining integration work

1. Route model loader, permission, command parser, and action executor failures through `NexusFailureExplainer`.
2. Show the explanation in chat, with retry only where safe.
3. Persist incident history and resolution status locally.
4. Add unit tests for every failure kind and the learning gate.
5. Build a reviewed training-data export pipeline for the from-scratch model.

This foundation does not automatically diagnose arbitrary native crashes, repair code, or train neural-network weights. Runtime components must provide accurate failure categories and verified facts.


## Shareable diagnostic report

The chat header exposes the clearly labeled **Логи** button (bug-report icon). The dialog shows a scrollable preview before sharing. The report is assembled on demand and can be copied or shared through Android's chooser; it is never uploaded automatically.

Included:
- app version, Android version, device model;
- whether the local model is loaded and whether the app is currently busy;
- the last 250 local journal entries and a simple error count.

Excluded:
- chat messages and saved knowledge;
- GGUF model files and their contents;
- private storage paths, email addresses, URLs, and values matching common credential patterns (redacted before export); hardware identity numbers such as IMEI/serial are not collected.

The report is capped at 32 KB. The journal remains app-private. Redaction is a best-effort safety filter, so users should still review the report before sharing it. This report does not collect Android logcat or crash dumps; native process crashes may therefore require a separate reproduction or platform-level capture.


## Mobile inference timeout policy (2026-11-30)

- Chat requests are capped at 160 generated tokens to avoid unnecessarily long responses on a phone.
- A 60-second watchdog requests cancellation through the native llama.cpp abort flag. The watchdog runs independently of the blocking JNI call; a timeout must not wait for the JNI call to return before requesting cancellation.
- A timeout is recorded as a local inference failure with elapsed duration and a human-readable explanation. The user must not be left with an indefinite “working” state.
- This is a bounded-wait safeguard, not proof that the model is fast enough. Real generation speed, cancellation responsiveness, and memory behavior must still be measured on the POCO F6.
- Do not claim the issue is resolved until an APK built from the change has been installed and a real on-device request has produced a response or a bounded timeout.


## Model output privacy and hybrid model direction (2026-11-30)

- Chat presentation passes raw model output through `NexusResponseSanitizer` before the response is shown or persisted.
- Complete `<think>...</think>` blocks are removed. If generation ends with an unclosed `<think>` block, the unfinished block and everything after it are withheld.
- The model prompt also asks for a user-facing answer only. Prompt wording is not treated as a security boundary; output filtering is the actual presentation safeguard.
- The raw model response is never written to the diagnostic journal. Diagnostics record only character counts and whether filtering changed the output.
- If filtering leaves no visible answer, NEXUS shows a safe retry hint instead of exposing internal text.
- Unit tests cover complete, unclosed, mixed-case, ordinary-text, and blank-output cases.
- Previous GGUF files are retained after a successful model replacement so a smaller candidate can be tested without deleting the current model. Only one model is loaded in native memory at a time.
- Target architecture: hybrid local inference. A compact 1–2B model is the fast path for routine chat and simple requests; a stronger 4B model is reserved for complex reasoning. Shared conversation history and local knowledge remain model-independent.
- This hybrid routing is a design target, not yet implemented. Do not claim automatic routing, simultaneous model loading, or device-side performance until code and POCO F6 tests confirm them.
