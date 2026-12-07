package com.jarvis.os

import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.runtime.BootIntegrityVerifier
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootIntegrityVerifierTest {
    @Test
    fun bootIntegrityVerifier_triggersSafeModeOnCrashLoop() {
        val chain = AuditChain().apply { append("BOOT", "init") }
        val clean = BootIntegrityVerifier.verifyStartup(LocalAppConfig(), chain, recentCrashCount = 0)
        assertTrue(clean.healthy)
        assertFalse(clean.safeModeRecommended)

        val crashLoop = BootIntegrityVerifier.verifyStartup(LocalAppConfig(), chain, recentCrashCount = 3)
        assertFalse(crashLoop.healthy)
        assertTrue(crashLoop.safeModeRecommended)
    }
}
