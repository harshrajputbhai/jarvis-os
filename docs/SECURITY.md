# JARVIS OS — Security Baseline (Phase 0)

- Secrets, tokens, PINs, and credentials must never be stored in plaintext in source code, logs, or version control[span_14](start_span)[span_14](end_span).
- `SecretRedactor` scrubs sensitive tokens/key-value secrets before formatting/logging[span_15](start_span)[span_15](end_span).
- `AuditChain` maintains a SHA-256 hash chain over recorded events[span_16](start_span)[span_16](end_span).
- `PinLockController` enforces PIN verification and cooldown backoff on repeated wrong attempts[span_17](start_span)[span_17](end_span).
- `ActionEngine` and `CapabilityRegistry` enforce allowlists, environment/permission/level checks, and explicit confirmation for high/max risk actions[span_18](start_span)[span_18](end_span).
