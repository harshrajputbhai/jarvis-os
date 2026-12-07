package com.jarvis.os.engine.modules

data class ModuleManifest(
    val id: String,
    val name: String,
    val version: String,
    val apiVersion: Int = 1,
    val requires: List<String> = emptyList(),
    val minAccessLevel: Int = 0,
    val permissions: List<String> = emptyList(),
    val dependsOn: List<String> = emptyList(),
    val provides: List<String> = emptyList(),
    val signature: String = "",
    val sha256: String = "",
    val defaultEnabled: Boolean = true
)

sealed class ModuleVerificationResult {
    data object Verified : ModuleVerificationResult()
    data class Rejected(val reasonCode: String, val reason: String) : ModuleVerificationResult()
}

object ModuleManifestVerifier {
    private val validIdRegex = Regex("""^[a-z0-9._-]{2,64}$""")
    private val sha256Regex = Regex("""^[a-fA-F0-9]{64}$""")

    fun verify(
        manifest: ModuleManifest,
        trustedPublicKeyPrefix: String = "ed25519:",
        allowUnsignedDevMode: Boolean = false
    ): ModuleVerificationResult {
        if (!validIdRegex.matches(manifest.id)) {
            return ModuleVerificationResult.Rejected("MOD_INVALID_ID", "Invalid module id '${manifest.id}'.")
        }
        if (manifest.name.isBlank() || manifest.version.isBlank()) {
            return ModuleVerificationResult.Rejected("MOD_MISSING_META", "Module name or version missing.")
        }
        if (manifest.apiVersion != 1) {
            return ModuleVerificationResult.Rejected("MOD_API_MISMATCH", "Unsupported module API ${manifest.apiVersion}.")
        }
        if (!sha256Regex.matches(manifest.sha256)) {
            return ModuleVerificationResult.Rejected("MOD_BAD_HASH", "Invalid or missing SHA-256 hash.")
        }
        if (!allowUnsignedDevMode && !manifest.signature.startsWith(trustedPublicKeyPrefix)) {
            return ModuleVerificationResult.Rejected("MOD_UNTRUSTED_SIG", "Module signature missing or untrusted.")
        }
        return ModuleVerificationResult.Verified
    }
}
