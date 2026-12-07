package com.jarvis.os

import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.health.SubsystemHealth
import com.jarvis.os.services.health.SubsystemState
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase0AuditHealthTest {
    @Test
    fun auditChain_redactsSecrets_andVerifiesIntegrity() {
        val chain = AuditChain()
        val e1 = chain.append("AUTH_PIN", "pin=123456 status=ok", 1000L)
        val e2 = chain.append("ACTION_RUN", "token=secret_xyz action=navigate:home", 2000L)

        assertFalse(e1.redactedDetail.contains("123456"))
        assertFalse(e2.redactedDetail.contains("secret_xyz"))
        assertTrue(e1.redactedDetail.contains("[REDACTED]"))
        assertTrue(chain.verifyChain())
    }

    @Test
    fun healthReport_reflectsSubsystemStates() {
        val report = SystemHealthReport(
            environment = EnvironmentType.NON_ROOT,
            offlineMode = true,
            vaultLocked = true,
            subsystems = listOf(
                SubsystemHealth("atoms", SubsystemState.READY, "Schema v1 loaded"),
                SubsystemHealth("vault", SubsystemState.LOCKED, "PIN lock active")
            )
        )
        assertEquals(EnvironmentType.NON_ROOT, report.environment)
        assertTrue(report.allCoreHealthy())
    }
}
