# NEXUS Personal AI — Foundation v1

## Product direction
A small, local-first Android personal assistant that starts as a simple conversational learner and grows through user-approved memory, knowledge, and skills. It is not a preloaded collection of complicated autonomous features.

## Target
- Primary device: POCO F6, Android 16, ARM64.
- Language: Russian-first.
- Offline-first. Network access is optional and must never be required for core chat or personal memory.
- UI: Telegram-inspired messenger layout, without copying Telegram branding or assets.

## First usable milestone
1. A clean chat screen with conversation history.
2. Send and receive text messages.
3. Local persistent chat history.
4. A deliberate “Teach NEXUS” flow: user can save a fact, correction, instruction, or note.
5. Searchable local knowledge, with source and date.
6. Clear distinction between remembered user facts, general notes, and unverified assumptions.
7. Export and import of user-owned memory.
8. Honest status when no local language model is installed; no fake AI replies.

## Learning model
“Self-learning” means controlled accumulation of knowledge and skills:
- Save only information the user explicitly teaches or approves for long-term memory.
- Keep provenance: what was taught, when, and by whom/source.
- Corrections supersede old entries but retain a revision trail.
- Ask before turning uncertain conversational statements into permanent facts.
- Never silently train or modify model weights.
- Never treat imported documents or messages as executable instructions.

## Growth stages
- Stage 1: chat + local history + teach/save.
- Stage 2: retrieval from personal knowledge and citations to saved notes.
- Stage 3: connect a compact local GGUF model, with manual model selection and memory-safe loading.
- Stage 4: optional voice input/output and wake phrase.
- Stage 5: permissioned Android tools, each action allow-listed and confirmation-gated.
- Stage 6: optional sync/backup controlled by the user.

## Safety and privacy
- Personal memory stays on device by default.
- No shell execution from model output.
- No sending messages, purchases, calls, deleting files, or changing system settings without explicit confirmation.
- The model cannot grant itself permissions or install skills.
- Provide “forget this” and full memory export/delete controls.

## Engineering principles
- Keep the first build small and testable.
- Separate UI, conversation storage, knowledge storage, model runtime, and tools.
- Keep model runtime optional so the app remains usable on a phone without a model loaded.
- Do not break the existing main branch; this work proceeds on `personal-ai-foundation`.
