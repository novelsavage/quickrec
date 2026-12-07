# QuickRec

**Hardware button → instant voice recording → send audio to any AI agent.**

> Built for *Global Engineer* (Week 10/11 — "One small thing" for Alesha Unpingco's visit).

---

## The Small Problem

When a task pops into your head—or you just want to clock in or capture a quick note—unlocking your phone, opening a memo app, and typing on a keyboard is too much friction. Even dedicated voice memo apps bury recordings inside one silo.

At the same time, smartphone makers are locking physical AI buttons to their own ecosystems (for example, the **Essential Key** on Nothing Phone (3a) is fixed to Nothing Essential Space).

## The One Thing: QuickRec

**QuickRec** is a minimal Android APK that turns a physical button into a zero-friction voice capture trigger that outputs standard `.m4a` audio to **whichever AI agent or workflow you choose**.

- **Trigger 1 — Power button long-press (any Android):** Registers as the system's Default Digital Assistant (`ACTION_ASSIST` / `VoiceInteractionService`) so long-pressing the power button starts recording immediately, even without opening an app.
- **Trigger 2 — Essential Key remap (Nothing Phone 3a):** Includes a built-in hardware-key learner (`AccessibilityService`) so after disabling Nothing's stock key packages via ADB, pressing the Essential Key directly toggles recording.
- **Audio handoff to any agent:**
  1. **Android Share Sheet (`ACTION_SEND`, `.m4a`)** — hand off in one tap to ChatGPT, Gemini, Claude, Slack, Obsidian, Drive, etc.
  2. **Auto Webhook POST (`multipart/form-data`)** — automatically upload the audio file on stop to your own agent endpoint (e.g., personal AI agent, n8n, custom server).
  3. **Standard local storage (`Recordings/QuickRec/`)** — accessible to any folder-sync or automation tool.

---

## Status (Working vs. Planned)

- **Current commit (v0 — Planning & Architecture):** Project specification, hardware-trigger design (Digital Assistant + Nothing Phone (3a) Essential Key), and test plan published.
- **In progress (v1 — Android APK):** Kotlin / Android SDK (API 35/36) build with `MediaRecorder` (`.m4a`), `ACTION_ASSIST` / `VoiceInteractionService`, built-in key-learning `AccessibilityService`, Android Share Sheet, and Webhook POST.
- **Planned before class (Dec 8):**
  - **One test:** Real-device usability test on Nothing Phone (3a) with a classmate/friend.
  - **One improvement:** Iterate on the biggest friction point found in testing and rebuild the APK.

*(Updated APK release and demo video will be added to this repository before the Dec 8 session.)*

---

## One Bigger Possibility

Hardware AI buttons (Nothing's Essential Key, Apple's Action Button, Android's power-button assistant) are proliferating across devices, yet each locks users into one vendor's assistant. QuickRec explores a **vendor-agnostic hardware-to-agent routing layer**: one physical gesture that sends clean voice/context to whichever AI agent or personal workflow the user trusts—across countries, platforms, and tools.

---

## Documentation

- [PLAN.md](./PLAN.md) — Detailed technical architecture, Nothing Phone (3a) Essential Key setup, and test/improvement plan (Japanese).
