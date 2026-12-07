# JARVIS OS (Android Mini-OS — MASTER BLUEPRINT v1.7)

Offline-first Android Mini-OS architecture built with **Kotlin**, **Jetpack Compose**, and **Material3**.

## Repository Structure

- **App & Build:** settings.gradle.kts, build.gradle.kts, app/build.gradle.kts, gradlew, app/proguard-rules.pro, app/src/main/AndroidManifest.xml
- **UI & Theme:** MainActivity.kt, Phase0ShellScreen.kt, Phase1AiConsoleSection.kt, Phase2DailyWorkspaceSection.kt, Phase3To6ModulesSection.kt, JarvisTheme.kt, and JSON assets under app/src/main/assets/
- **Core & Services:** State store, event bus, allowlisted action engine, capability registry, atom parser/evaluator/inspector, secret redactor, hash-chained audit log, vault policy guard, PIN lock, feature flags, config & backup verifier, boot integrity verifier, diagnostics snapshot engine, and atomic JSON PersistentStorageEngine
- **AI & Modules:** ModelRegistry, ModelDownloadPlanner, ModelDownloadService, AiRuntimeGuard, AiSessionManager, LocalInferenceEngine / SafeLocalInferenceStub / LocalInferenceBridge, AiOrchestrator, NotesAndTasksRepository, SafeCalculator, FocusTimerController, KnowledgeStudyEngine, VoiceCommandRouter, BridgeCommandGuard, AutomationRuleEngine, and AppServicesCoordinator
- **Scripts & CI:** scripts/verify_repo_layout.sh, scripts/validate_assets.sh, scripts/check_kotlin_syntax.sh, scripts/generate_repo_index.sh, scripts/export_repo_bundle.sh, scripts/run_all_checks.sh, and .github/workflows/android-ci.yml

## Local Checks & Bundle Export

Run: `sh scripts/run_all_checks.sh`
