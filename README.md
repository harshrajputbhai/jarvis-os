# JARVIS OS (Android Mini-OS — v0.7.0-foundation)

Offline-first Android Mini-OS architecture built with **Kotlin**, **Jetpack Compose**, and **Material3**.

## Repository Structure

- **App & Build:** `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradlew`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
- **UI & Theme:** `MainActivity.kt`, `Phase0ShellScreen.kt`, `Phase1AiConsoleSection.kt`, `Phase2DailyWorkspaceSection.kt`, `Phase3To6ModulesSection.kt`, `JarvisTheme.kt`, and JSON assets under `app/src/main/assets/`
- **Core & Services:** State store, event bus, allowlisted action engine, capability registry, atom parser/evaluator/inspector, secret redactor, hash-chained audit log, vault policy guard, PIN lock controller, feature flags, config & backup verifier, boot integrity verifier, diagnostics snapshot engine, and atomic JSON `PersistentStorageEngine`
- **AI & Modules (Scaffold / Stub Runtime):** `ModelRegistry` (catalog schema), `ModelDownloadPlanner` & `ModelDownloadService` (chunk state-machine simulation), `AiRuntimeGuard`, `AiSessionManager`, `LocalInferenceEngine` / `SafeLocalInferenceStub` / `LocalInferenceBridge` (safe stub runtime pending native JNI integration), `AiOrchestrator`, `NotesAndTasksRepository`, `SafeCalculator`, `FocusTimerController`, `KnowledgeStudyEngine`, `VoiceCommandRouter`, `BridgeCommandGuard`, `AutomationRuleEngine`, and `AppServicesCoordinator`
- **Scripts & CI:** `scripts/verify_repo_layout.sh`, `scripts/generate_repo_index.sh`, `scripts/export_repo_bundle.sh`, and `.github/workflows/android-ci.yml`

## Local Checks

Run: `sh scripts/verify_repo_layout.sh`
