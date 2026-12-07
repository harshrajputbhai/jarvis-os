package com.jarvis.os

import com.jarvis.os.services.flags.FeatureFlagStore
import com.jarvis.os.services.security.PinLockController
import com.jarvis.os.services.security.PinUnlockResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0SecurityFlagsTest {
    @Test
    fun featureFlags_defaultPhase0Enabled_andFuturePhasesOff() {
        val store = FeatureFlagStore()
        assertTrue(store.isEnabled("phase0.foundation"))
        assertFalse(store.isEnabled("phase1.ai_core"))
        assertFalse(store.isEnabled("phase6.automation_agent"))
    }

    @Test
    fun pinLock_unlocksOnCorrectPin_andAppliesBackoffOnRepeatedFailures() {
        val pin = PinLockController()
        assertTrue(pin.setPin("4829"))

        pin.lockNow()
        assertTrue(pin.isLocked(1000L))

        val wrong = pin.unlock("0000", nowMs = 1000L)
        assertTrue(wrong is PinUnlockResult.WrongPin)

        val ok = pin.unlock("4829", nowMs = 2000L)
        assertTrue(ok is PinUnlockResult.Unlocked)
        assertFalse(pin.isLocked(2000L))

        pin.lockNow()
        var lastResult: PinUnlockResult? = null
        for (i in 1..5) {
            lastResult = pin.unlock("9999", nowMs = 3000L + i * 100L)
        }
        assertTrue(lastResult is PinUnlockResult.LockedOut)
        assertEquals(29_800L, (lastResult as PinUnlockResult.LockedOut).retryAfterMs)
    }
}
