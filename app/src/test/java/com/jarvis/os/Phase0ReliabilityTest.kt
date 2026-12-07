package com.jarvis.os

import com.jarvis.os.engine.errors.ErrorCategory
import com.jarvis.os.engine.errors.ErrorRegistry
import com.jarvis.os.services.config.BackupVerifier
import com.jarvis.os.services.config.LocalAppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0ReliabilityTest {
    @Test
    fun errorRegistry_exposesStableCategories() {
        assertEquals(ErrorCategory.SECURITY, ErrorRegistry.PIN_LOCKED_OUT.category)
        assertTrue(ErrorRegistry.ATOM_INVALID_SCHEMA.recoverable)
    }

    @Test
    fun configAndBackup_normalizeAndVerifyIntegrity() {
        val cfg = LocalAppConfig(autoLockSeconds = 1).normalized()
        assertEquals(15, cfg.autoLockSeconds)

        val payload = """{"config":"ok"}"""
        val hash = BackupVerifier.computeSha256Hex(payload)
        assertTrue(BackupVerifier.verifyPayload(payload, hash))
        assertFalse(BackupVerifier.verifyPayload(payload, "0".repeat(64)))
    }
}
