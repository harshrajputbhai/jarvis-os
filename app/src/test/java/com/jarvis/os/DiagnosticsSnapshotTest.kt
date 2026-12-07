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
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsSnapshotTest {
    @Test
    fun diagnosticsEngine_capturesCountsAuditAndRedactedSummary() {
        val repo = NotesAndTasksRepository().apply {
            upsertNote("n1", "Key Note", "api_key=secret_xyz_999", listOf("ops"))
            addTask("t1", "Ship snapshot", priority = 1)
            addTask("t2", "Already done", priority = 2)
            toggleTask("t2")
        }
        val chain = AuditChain().apply {
            append("BOOT_OK", "token=super_secret")
        }
        val health = SystemHealthReport(
            environment = EnvironmentType.NON_ROOT,
            offlineMode = true,
            vaultLocked = true,
            subsystems = listOf(
                SubsystemHealth("core", SubsystemState.READY, "ok"),
                SubsystemHealth("vault", SubsystemState.LOCKED, "locked")
            )
        )
        val guard = DeviceGuardSnapshot(
            environment = EnvironmentType.NON_ROOT,
            availableRamMb = 2560L,
            thermalState = ThermalStateLevel.NOMINAL
        )

        val snap = DiagnosticsSnapshotEngine.capture(health, guard, chain, repo)
        assertEquals(1, snap.notesCount)
        assertEquals(1, snap.openTasksCount)
        assertEquals(1, snap.readySubsystemsCount)
        assertEquals(2, snap.totalSubsystemsCount)
        assertTrue(snap.auditSummary.chainValid)
        assertTrue(snap.redactedSummaryLine.contains("Audit=1"))
    }
}
