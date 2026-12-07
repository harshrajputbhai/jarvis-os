package com.jarvis.os.services.security

data class VaultEntryPolicyResult(
    val allowed: Boolean,
    val sanitizedValue: String,
    val reasonCode: String
)

object VaultPolicyGuard {
    private val suspiciousKeyRegex = Regex("""(?i)(password|passwd|secret|token|api[_-]?key|private[_-]?key)""")

    fun validateForStorage(key: String, rawValue: String): VaultEntryPolicyResult {
        val cleanKey = key.trim()
        val redacted = SecretRedactor.redact(rawValue.trim())

        if (cleanKey.isEmpty() || cleanKey.length > 80) {
            return VaultEntryPolicyResult(
                allowed = false,
                sanitizedValue = "",
                reasonCode = "VAULT_INVALID_KEY"
            )
        }
        if (redacted.isEmpty()) {
            return VaultEntryPolicyResult(
                allowed = false,
                sanitizedValue = "",
                reasonCode = "VAULT_EMPTY_VALUE"
            )
        }
        if (suspiciousKeyRegex.containsMatchIn(cleanKey) && redacted != rawValue.trim()) {
            return VaultEntryPolicyResult(
                allowed = true,
                sanitizedValue = redacted,
                reasonCode = "VAULT_REDACTED_STORED"
            )
        }
        return VaultEntryPolicyResult(
            allowed = true,
            sanitizedValue = redacted,
            reasonCode = "VAULT_OK"
        )
    }
}
