# JARVIS OS

Android-first personal AI and modular OS layer built phase-by-phase according to `JARVIS OS — MASTER BLUEPRINT v1.7`.

## Architecture Coverage (Phases 0–6 Base)
- **Phase 0 (Foundation):** Design tokens (`dark.json`, `amoled.json`), `JarvisTheme`, `Phase0ShellScreen`, Atom parser/safe DSL/tree evaluator/override store/inspector, `ActionEngine`, `CapabilityRegistry` (`LockState`), `SecretRedactor`, `AuditChain`, `SystemHealthReport`, `FeatureFlagStore`, `PinLockController`, `EventBus`, `StateStore`, `ModuleManifestVerifier`, `ErrorRegistry`, `LocalAppConfig` + `BackupVerifier`, and `RuntimeGuard`.
- **Phase 1 (AI Core):** `ModelRegistry`, `ModelDownloadPlanner`, `AiRuntimeGuard`, `AiSessionManager`, `LocalInferenceEngine` (`SafeLocalInferenceStub`), `AiOrchestrator`, and `Phase1AiConsoleSection`.
- **Phase 2 (Daily Modules):** `NotesAndTasksRepository`, `SafeCalculator`, and `FocusTimerController`.
- **Phase 3 & 4 (Study & Voice):** `KnowledgeStudyEngine` and `VoiceCommandRouter`.
- **Phase 5 (PC Bridge):** `BridgeCommandGuard`.
- **Phase 6 (Automation):** `AutomationRuleEngine`.
