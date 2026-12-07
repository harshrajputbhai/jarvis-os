package com.jarvis.os.engine.modules

data class ModuleManifest(
    val id: String,
    val name: String,
    val version: String,
    val signature: String,
    val sha256: String
)

sealed class ModuleVerificationResult {
    data class Verified(val moduleId: String) : ModuleVerificationResult()
    data class Rejected(val code: String, val reason: String) : ModuleVerificationResult()
}

object ModuleManifestVerifier {
    private val sha256Regex = Regex("""^[a-fA-F0-9]{64}$""")

    fun verify(manifest: ModuleManifest): ModuleVerificationResult {
        if (manifest.id.isBlank() || manifest.name.isBlank() || manifest.version.isBlank()) {
            return ModuleVerificationResult.Rejected("MOD_INVALID_META", "Module metadata incomplete.")
        }
        if (!manifest.signature.startsWith("ed25519:")) {
            return ModuleVerificationResult.Rejected("MOD_BAD_SIG", "Module signature missing or invalid scheme.")
        }
        if (!sha256Regex.matches(manifest.sha256)) {
            return ModuleVerificationResult.Rejected("MOD_BAD_HASH", "Module SHA-256 hash invalid.")
        }
        return ModuleVerificationResult.Verified(manifest.id)
    }
}
