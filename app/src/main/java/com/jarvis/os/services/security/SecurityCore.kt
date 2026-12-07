package com.jarvis.os.services.security

import java.security.MessageDigest

object SecretRedactor {
    private val kvSecretRegex = Regex(
        """(?i)\b(api[_-]?key|apikey|token|bearer|password|passwd|secret|private[_-]?key)\s*[:=]\s*([^\s,;]+)""",
        RegexOption.IGNORE_CASE
    )

    fun redact(input: String): String {
        return kvSecretRegex.replace(input) { match ->
            val keyPart = match.groupValues[1]
            "$keyPart=[REDACTED]"
        }
    }
}

data class AuditEntry(
    val index: Int,
    val event: String,
    val redactedDetail: String,
    val prevHash: String,
    val hash: String
)

class AuditChain {
    private val entries = ArrayList<AuditEntry>()
    private var lastHash = "GENESIS"

    fun append(event: String, rawDetail: String): AuditEntry {
        val cleanDetail = SecretRedactor.redact(rawDetail)
        val idx = entries.size
        val material = "$idx|$event|$cleanDetail|$lastHash"
        val digest = sha256Hex(material)
        val entry = AuditEntry(
            index = idx,
            event = event,
            redactedDetail = cleanDetail,
            prevHash = lastHash,
            hash = digest
        )
        entries.add(entry)
        lastHash = digest
        return entry
    }

    fun snapshot(): List<AuditEntry> = entries.toList()

    fun verifyChain(): Boolean {
        var expectedPrev = "GENESIS"
        entries.forEachIndexed { idx, item ->
            if (item.index != idx || item.prevHash != expectedPrev) return false
            val expectedHash = sha256Hex("${item.index}|${item.event}|${item.redactedDetail}|${item.prevHash}")
            if (item.hash != expectedHash) return false
            expectedPrev = item.hash
        }
        return true
    }

    private fun sha256Hex(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

sealed class PinUnlockResult {
    data object Unlocked : PinUnlockResult()
    data class LockedOut(val retryAfterMs: Long) : PinUnlockResult()
    data class InvalidPin(val attemptsRemaining: Int) : PinUnlockResult()
}

class PinLockController {
    private var pinHash: String? = null
    private var locked: Boolean = false
    private var failedAttempts: Int = 0
    private var lockoutUntilMs: Long = 0L

    fun setPin(pin: String): Boolean {
        val trimmed = pin.trim()
        if (trimmed.length !in 4..8 || !trimmed.all { it.isDigit() }) return false
        pinHash = hashPin(trimmed)
        failedAttempts = 0
        lockoutUntilMs = 0L
        return true
    }

    fun lockNow() {
        locked = true
    }

    fun isLocked(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (nowMs < lockoutUntilMs) return true
        return locked
    }

    fun unlock(candidatePin: String, nowMs: Long = System.currentTimeMillis()): PinUnlockResult {
        if (nowMs < lockoutUntilMs) {
            return PinUnlockResult.LockedOut(lockoutUntilMs - nowMs)
        }
        val expected = pinHash ?: run {
            locked = false
            return PinUnlockResult.Unlocked
        }
        if (hashPin(candidatePin.trim()) == expected) {
            locked = false
            failedAttempts = 0
            lockoutUntilMs = 0L
            return PinUnlockResult.Unlocked
        }
        failedAttempts++
        if (failedAttempts >= 3) {
            val backoffMs = 5000L * (1L shl (failedAttempts - 3).coerceAtMost(4))
            lockoutUntilMs = nowMs + backoffMs
            return PinUnlockResult.LockedOut(backoffMs)
        }
        return PinUnlockResult.InvalidPin((3 - failedAttempts).coerceAtLeast(0))
    }

    private fun hashPin(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
