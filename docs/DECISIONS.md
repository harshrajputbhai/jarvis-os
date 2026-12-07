# JARVIS OS — DECISIONS.md

- **D1 (UI Renderer):** Jetpack Compose + Material3 primary renderer; Atom Engine declarative schema, overrides, and inspector only (no custom tree-diff renderer).
- **D2 (Local AI Runtime):** `llama.cpp` (Phase 1 with RAM, checksum, and thermal checks).
- **D3 (First Local Model):** `Qwen2.5-0.5B-Instruct Q4` (Phase 1).
- **D4 (PC Companion):** Phase 5 scope; Android-first in V1.
- **D5 (Repository):** Private repository recommended.
- **D6 (Android SDK):** `minSdk 26` (Android 8.0+), `targetSdk` latest stable.
- **D7 (Module Signing):** Owner Ed25519 signing key kept offline; public key embedded in app.
- **D8 (Phase Discipline):** One phase at a time (`Phase 0` first), small reviewable steps, no unapproved scope creep.
