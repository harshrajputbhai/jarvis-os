# JARVIS OS — Architecture & Sprint Decisions

- **Target Platform:** Android (Compose + Material3 + Kotlin), offline-first local AI architecture (`MASTER BLUEPRINT v1.7`).
- **Security & Governance:** Allowlisted actions, access-level & capability checks, secret redaction (`SecretRedactor`), vault policy guard (`VaultPolicyGuard`), and hash-chained audit logs (`AuditChain`).
- **Storage & Boot:** Atomic JSON state persistence (`PersistentStorageEngine`) and startup integrity/crash-loop verification (`BootIntegrityVerifier`).
- **Build & CI:** Gradle + GitHub Actions (`android-ci.yml`) running unit tests, Android test compilation, and debug APK build.
