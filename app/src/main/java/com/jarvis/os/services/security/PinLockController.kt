package com.jarvis.os.services.security

import com.jarvis.os.services.storage.PersistentStorageEngine
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

sealed class PinUnlockResult {
    object Unlocked : PinUnlockResult()
    data class WrongPin(val remainingAttempts: Int) : PinUnlockResult()
    data class LockedOut(val retryAfterMs: Long) : PinUnlockResult()
    object PinNotConfigured : PinUnlockResult()
}

class PinLockController(
    private val maxAttemptsBeforeLockout: Int = 3,
    private val baseLockoutMs: Long = 30_000L,
    private val storageEngine: PersistentStorageEngine? = null,
    private val storageKey: String = "security_pin_state"
) {
    private var saltBytes: ByteArray? = null
    private var pinHash: ByteArray? = null
    private var locked: Boolean = false
    private var failedAttempts: Int = 0
    private var lockedUntilMs: Long = 0L

    init {
        restoreState()
    }

    fun hasPin(): Boolean = pinHash != null && saltBytes != null

    fun setPin(rawPin: String): Boolean {
        val clean = rawPin.trim()
        if (clean.length !in 4..8 || !clean.all { it.isDigit() }) {
            return false
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        saltBytes = salt
        pinHash = pbkdf2(clean, salt)
        failedAttempts = 0
        lockedUntilMs = 0L
        locked = false
        persistState()
        return true
    }

    fun lockNow() {
        if (hasPin()) {
            locked = true
            persistState()
        }
    }

    fun isLocked(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!hasPin()) return false
        return locked || nowMs < lockedUntilMs
    }

    fun unlock(rawPin: String, nowMs: Long = System.currentTimeMillis()): PinUnlockResult {
        val expected = pinHash ?: return PinUnlockResult.PinNotConfigured
        val salt = saltBytes ?: return PinUnlockResult.PinNotConfigured

        if (nowMs < lockedUntilMs) {
            return PinUnlockResult.LockedOut(lockedUntilMs - nowMs)
        }

        val candidate = pbkdf2(rawPin.trim(), salt)
        if (MessageDigest.isEqual(expected, candidate)) {
            failedAttempts = 0
            lockedUntilMs = 0L
            locked = false
            persistState()
            return PinUnlockResult.Unlocked
        }

        failedAttempts++
        if (failedAttempts >= maxAttemptsBeforeLockout) {
            val exponent = (failedAttempts - maxAttemptsBeforeLockout).coerceAtMost(5)
            val backoff = baseLockoutMs * (1L shl exponent)
            lockedUntilMs = nowMs + backoff
            locked = true
            persistState()
            return PinUnlockResult.LockedOut(backoff)
        }

        locked = true
        persistState()
        return PinUnlockResult.WrongPin(maxAttemptsBeforeLockout - failedAttempts)
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 100_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun persistState() {
        val engine = storageEngine ?: return
        val enc = Base64.getEncoder()
        val payload = listOf(
            saltBytes?.let { enc.encodeToString(it) } ?: "",
            pinHash?.let { enc.encodeToString(it) } ?: "",
            locked.toString(),
            failedAttempts.toString(),
            lockedUntilMs.toString()
        ).joinToString("|")
        engine.writeString(storageKey, payload)
    }

    private fun restoreState() {
        val raw = storageEngine?.readString(storageKey) ?: return
        val parts = raw.split("|")
        if (parts.size != 5) return
        val dec = Base64.getDecoder()
        if (parts[0].isNotEmpty() && parts[1].isNotEmpty()) {
            saltBytes = dec.decode(parts[0])
            pinHash = dec.decode(parts[1])
        }
        locked = parts[2].toBooleanStrictOrNull() ?: false
        failedAttempts = parts[3].toIntOrNull() ?: 0
        lockedUntilMs = parts[4].toLongOrNull() ?: 0L
    }
}
