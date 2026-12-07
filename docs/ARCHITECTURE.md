# JARVIS OS — Architecture Overview (Phase 0)

- **UI Layer:** Jetpack Compose + Material3 (`JarvisTheme`, `Phase0ShellScreen`) driven by validated Atom definitions and design tokens[span_11](start_span)[span_11](end_span).
- **Engine Layer:** `AtomJsonParser`, `SafeExpressionEvaluator`, `AtomTreeEvaluator`, `ActionEngine`, `EventBus`, `StateStore`, and `ModuleManifestVerifier`[span_12](start_span)[span_12](end_span).
- **Services Layer:** `CapabilityRegistry` (`LockState`), `SecretRedactor`, `AuditChain`, `SystemHealthReport`, `FeatureFlagStore`, and `PinLockController`[span_13](start_span)[span_13](end_span).
