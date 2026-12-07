package com.jarvis.os

import com.jarvis.os.modules.automation.AuditSummaryReporter
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6AuditReporterTest {
    @Test
    fun auditSummaryReporter_aggregatesEventsAndKeepsChainValid() {
        val chain = AuditChain()
        chain.append("BOOT_CHECK", "status=ok")
        chain.append("AI_TURN", "token=leak_attempt_456 model=qwen")

        val report = AuditSummaryReporter.summarize(chain)
        assertTrue(report.chainValid)
        assertEquals(2, report.totalEntries)
        assertEquals(1, report.countsByEvent["BOOT_CHECK"])
        assertEquals(1, report.countsByEvent["AI_TURN"])
        assertFalse(report.latestRedactedPreview.contains("leak_attempt_456"))
        assertTrue(report.latestRedactedPreview.contains("[REDACTED]"))
    }
}
