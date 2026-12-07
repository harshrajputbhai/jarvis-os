package com.jarvis.os.services.config

import java.security.MessageDigest

data class LocalAppConfig(
    val schemaVersion: Int = 1,
    val activeThemeAsset: String = "tokens/dark.json",
    val lowRamMode: Boolean = false,
    val autoLockSeconds: Int = 120
) {
    fun normalized(): LocalAppConfig = copy(
        schemaVersion = 1,
        activeThemeAsset = activeThemeAsset.ifBlank { "tokens/dark.json" },
        autoLockSeconds = autoLockSeconds.coerceIn(15, 3600)
    )
}

data class BackupManifest(
    val formatVersion: Int = 1,
    val createdAtMs: Long,
    val categories: List<String>,
    val payloadSha256: String
)

object BackupVerifier {
    fun computeSha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPayload(payload: String, expectedSha256: String): Boolean {
        if (expectedSha256.isBlank()) return false
        return computeSha256Hex(payload).equals(expectedSha256.trim(), ignoreCase = true)
    }
}
