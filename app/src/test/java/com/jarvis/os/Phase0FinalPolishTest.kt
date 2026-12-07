package com.jarvis.os

import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.flags.FeatureFlagStore
import com.jarvis.os.services.security.PinLockController
import com.jarvis.os.services.security.PinUnlockResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0FinalPolishTest {
    @Test
    fun phase0_finalCheck_configFlagsAndPinFlow() {
        val cfg = LocalAppConfig(autoLockSeconds = 90).normalized()
        assertEquals(90, cfg.autoLockSeconds)
        assertEquals("tokens/dark.json", cfg.activeThemeAsset)

        val flags = FeatureFlagStore()
        assertTrue(flags.isEnabled("phase0.foundation"))
        assertFalse(flags.isEnabled("phase1.ai_core"))

        val pin = PinLockController()
        assertTrue(pin.setPin("7391"))
        pin.lockNow()
        assertTrue(pin.isLocked(5000L))
        val ok = pin.unlock("7391", nowMs = 5100L)
        assertTrue(ok is PinUnlockResult.Unlocked)
        assertFalse(pin.isLocked(5100L))
    }
}
