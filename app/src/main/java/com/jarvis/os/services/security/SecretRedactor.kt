package com.jarvis.os.services.security

object SecretRedactor {
    private val bearerPattern = Regex("""(?i)(bearer\s+)[A-Za-z0-9._\-~+/=]+""")
    private val keyValuePattern = Regex("""(?i)\b(api[_-]?key|token|secret|pin|password|passphrase)\b\s*[:=]\s*["']?[^\s"']+["']?""")

    fun redact(input: String): String {
        val noBearer = bearerPattern.replace(input) { "${it.groupValues[1]}[REDACTED]" }
        return keyValuePattern.replace(noBearer) { "${it.groupValues[1]}=[REDACTED]" }
    }
}
