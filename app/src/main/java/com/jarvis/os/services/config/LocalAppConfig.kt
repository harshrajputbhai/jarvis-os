package com.jarvis.os.services.config

import java.security.MessageDigest

data class LocalAppConfig(
    val activeThemeAsset: String = "tokens/dark.json",
    val autoLockSeconds: Int = 120,
    val offlineFirst: Boolean = true
) {
    fun normalized(): LocalAppConfig {
        val validTheme = when (activeThemeAsset.trim()) {
            "tokens/dark.json", "tokens/amoled.json" -> activeThemeAsset.trim()
            else -> "tokens/dark.json"
        }
        return copy(
            activeThemeAsset = validTheme,
            autoLockSeconds = autoLockSeconds.coerceIn(15, 3600),
            offlineFirst = offlineFirst
        )
    }
}

object BackupVerifier {
    fun sha256Hex(payload: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPayload(payload: String, expectedSha256Hex: String): Boolean =
        sha256Hex(payload).equals(expectedSha256Hex.trim(), ignoreCase = true)
}
