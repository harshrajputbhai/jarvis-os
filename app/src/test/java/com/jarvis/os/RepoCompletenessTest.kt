package com.jarvis.os

import com.jarvis.os.services.errors.ErrorRegistry
import com.jarvis.os.services.security.PinLockController
import com.jarvis.os.services.security.PinUnlockResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoCompletenessTest {
    @Test
    fun pinLock_andErrorRegistry_handleInvalidInputsAndBackoff() {
        val pin = PinLockController()
        assertFalse(pin.setPin("12"))
        assertFalse(pin.setPin("abcd"))
        assertTrue(pin.setPin("2580"))

        pin.lockNow()
        assertTrue(pin.isLocked(1000L))

        val r1 = pin.unlock("0000", 1000L)
        assertTrue(r1 is PinUnlockResult.InvalidPin)

        val r2 = pin.unlock("0000", 1100L)
        assertTrue(r2 is PinUnlockResult.InvalidPin)

        val r3 = pin.unlock("0000", 1200L)
        assertTrue(r3 is PinUnlockResult.LockedOut)

        val fallbackErr = ErrorRegistry.resolve("CUSTOM_UNKNOWN_CODE")
        assertEquals("GENERAL", fallbackErr.category)
    }
}
