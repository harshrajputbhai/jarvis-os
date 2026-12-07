package com.jarvis.os.services.security

data class VaultValidationResult(
    val allowed: Boolean,
    val sanitizedValue: String,
    val reasonCode: String
)

object VaultPolicyGuard {
    private val validKeyRegex = Regex("""^[a-zA-Z0-9._-]{2,64}$""")

    fun validateForStorage(key: String, rawValue: String): VaultValidationResult {
        val cleanKey = key.trim()
        if (!validKeyRegex.matches(cleanKey)) {
            return VaultValidationResult(
                allowed = false,
                sanitizedValue = "",
                reasonCode = "VAULT_INVALID_KEY"
            )
        }
        if (rawValue.isBlank() || rawValue.length > 4096) {
            return VaultValidationResult(
                allowed = false,
                sanitizedValue = "",
                reasonCode = "VAULT_INVALID_VALUE_SIZE"
            )
        }
        val redacted = SecretRedactor.redact(rawValue)
        return VaultValidationResult(
            allowed = true,
            sanitizedValue = redacted,
            reasonCode = "VAULT_OK"
        )
    }
}
