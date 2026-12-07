package com.jarvis.os

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.diagnostics.DiagnosticsSnapshotEngine
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.env.ThermalStateLevel
import com.jarvis.os.services.health.SubsystemHealth
import com.jarvis.os.services.health.SubsystemState
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.security.AuditChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsSnapshotTest {
    @Test
    fun diagnosticsSnapshot_aggregatesHealthGuardAuditAndDailyCounts() {
        val health = SystemHealthReport(
            environment = EnvironmentType.NON_ROOT,
            offlineMode = true,
            vaultLocked = true,
            subsystems = listOf(SubsystemHealth("core", SubsystemState.READY, "ok"))
        )
        val guard = DeviceGuardSnapshot(
            environment = EnvironmentType.NON_ROOT,
            availableRamMb = 2048L,
            thermalState = ThermalStateLevel.NOMINAL
        )
        val audit = AuditChain().apply {
            append("DIAG_CHECK", "bearer=secret_diag_token_999")
        }
        val repo = NotesAndTasksRepository().apply {
            upsertNote("n1", "Title", "Body")
            addTask("t1", "Open task")
            addTask("t2", "Done task")
            toggleTask("t2")
        }

        val snap = DiagnosticsSnapshotEngine.capture(health, guard, audit, repo)
        assertTrue(snap.auditSummary.chainValid)
        assertEquals(1, snap.openTasksCount)
        assertEquals(1, snap.notesCount)
        assertFalse(snap.redactedSummaryLine.contains("secret_diag_token_999"))
        assertTrue(snap.auditSummary.latestRedactedPreview.contains("[REDACTED]"))
    }
}
