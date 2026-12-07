package com.jarvis.os

import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.runtime.BootIntegrityVerifier
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertTrue
import org.junit.Test

class MainActivityTest {
    @Test
    fun startupConfigAndBootIntegrity_passDefaultChecks() {
        val cfg = LocalAppConfig().normalized()
        val chain = AuditChain().apply { append("APP_LAUNCH", "MainActivity onCreate") }
        val report = BootIntegrityVerifier.verifyStartup(cfg, chain, recentCrashCount = 0)
        assertTrue(report.healthy)
    }
}
