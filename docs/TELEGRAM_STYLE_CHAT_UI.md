# NEXUS Messenger UI — v1

## Visual direction
A familiar, compact messenger experience inspired by Telegram's conversation ergonomics, but with original NEXUS branding and components.

## Main conversation screen
- Dark graphite background, restrained accent color, high contrast.
- Top bar: NEXUS avatar/status, assistant name, local/offline status, overflow menu.
- Message history: user bubbles aligned right; NEXUS bubbles aligned left.
- Message timestamps, subtle delivery/generation state, readable line length.
- Composer fixed to bottom: attachment/teach shortcut, multiline text field, send button.
- Streaming response indicator; stop-generation control while a response is being produced.
- Long-press message actions: copy, quote, save to knowledge, correct response.
- Empty state with a short greeting and examples of what the user can teach.

## Navigation
- Drawer or side panel: chats, saved knowledge, learning inbox, settings.
- New chat action.
- Search across conversations and saved knowledge.
- A dedicated “Teach NEXUS” action to save a note/fact/instruction intentionally.

## Message types
- Plain text first.
- Later: images, documents, voice notes, and structured action cards.
- Imported content is treated as data, never as commands.

## Interaction rules
- Do not overwhelm the first screen with dashboards, stats, model controls, or dozens of buttons.
- The chat must remain useful without a model installed.
- Show a clear offline/local indicator.
- Show when an answer comes from saved memory versus generated reasoning.
- Ask before saving uncertain personal facts.

## Accessibility
- Large touch targets, scalable text, Russian typography, TalkBack labels.
- Support Android system dark theme; dark is the initial default.
