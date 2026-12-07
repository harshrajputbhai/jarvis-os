package com.jarvis.os.services.security

import java.security.MessageDigest

sealed class PinUnlockResult {
    data class Unlocked(val remainingAttempts: Int) : PinUnlockResult()
    data class WrongPin(val failedAttempts: Int, val cooldownSeconds: Long) : PinUnlockResult()
    data class LockedOut(val cooldownSeconds: Long) : PinUnlockResult()
}

class PinLockController(
    private val saltHex: String = "jarvis_phase0_default_salt",
    private val maxFreeAttempts: Int = 5
) {
    private var pinHashHex: String? = null
    private var failedAttempts: Int = 0
    private var lockedUntilMs: Long = 0L
    private var isLockedState: Boolean = true

    fun setPin(rawPin: String): Boolean {
        val clean = rawPin.trim()
        if (clean.length < 4 || clean.length > 12) return false
        pinHashHex = hashPin(clean)
        failedAttempts = 0
        lockedUntilMs = 0L
        isLockedState = false
        return true
    }

    fun isPinConfigured(): Boolean = pinHashHex != null

    fun isLocked(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (lockedUntilMs > nowMs) return true
        return isLockedState
    }

    fun lockNow() {
        isLockedState = true
    }

    fun remainingCooldownSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        if (lockedUntilMs <= nowMs) return 0L
        return ((lockedUntilMs - nowMs) + 999L) / 1000L
    }

    fun unlock(rawPin: String, nowMs: Long = System.currentTimeMillis()): PinUnlockResult {
        if (lockedUntilMs > nowMs) {
            return PinUnlockResult.LockedOut(remainingCooldownSeconds(nowMs))
        }
        val expected = pinHashHex
            ?: return PinUnlockResult.WrongPin(failedAttempts, 0L)

        val candidate = hashPin(rawPin.trim())
        return if (candidate == expected) {
            failedAttempts = 0
            lockedUntilMs = 0L
            isLockedState = false
            PinUnlockResult.Unlocked(maxFreeAttempts)
        } else {
            failedAttempts += 1
            val cooldownSec = calculateBackoffSeconds(failedAttempts)
            if (cooldownSec > 0L) {
                lockedUntilMs = nowMs + (cooldownSec * 1000L)
            }
            isLockedState = true
            PinUnlockResult.WrongPin(failedAttempts, cooldownSec)
        }
    }

    private fun calculateBackoffSeconds(fails: Int): Long {
        return when {
            fails >= 10 -> 300L
            fails >= maxFreeAttempts -> 30L
            else -> 0L
        }
    }

    private fun hashPin(pin: String): String {
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
