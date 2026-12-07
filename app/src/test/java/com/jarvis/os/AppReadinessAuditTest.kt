package com.jarvis.os

import com.jarvis.os.engine.state.OsAction
import com.jarvis.os.engine.state.StateStore
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.config.BackupVerifier
import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.diagnostics.DiagnosticsSnapshotEngine
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.env.EnvironmentType
import com.jarvis.os.services.env.ThermalStateLevel
import com.jarvis.os.services.errors.ErrorRegistry
import com.jarvis.os.services.flags.FeatureFlagStore
import com.jarvis.os.services.health.SubsystemHealth
import com.jarvis.os.services.health.SubsystemState
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.runtime.BootIntegrityVerifier
import com.jarvis.os.services.runtime.GuardOutcome
import com.jarvis.os.services.runtime.RuntimeGuard
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.VaultPolicyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppReadinessAuditTest {
    @Test
    fun readinessAudit_verifiesConfigGuardErrorRegistryAndDiagnostics() {
        val cfg = LocalAppConfig("tokens/amoled.json", autoLockSeconds = 10, offlineFirst = true).normalized()
        assertEquals("tokens/amoled.json", cfg.activeThemeAsset)
        assertEquals(15, cfg.autoLockSeconds)

        val payload = "jarvis-backup-v1"
        val hash = BackupVerifier.sha256Hex(payload)
        assertTrue(BackupVerifier.verifyPayload(payload, hash))
        assertFalse(BackupVerifier.verifyPayload("tampered", hash))

        val guarded = RuntimeGuard.runSafely("audit_boom") {
            throw IllegalStateException("simulated failure")
        }
        assertTrue(guarded is GuardOutcome.ContainedFailure)

        val err = ErrorRegistry.resolve("MODEL_LOW_RAM")
        assertEquals("AI", err.category)

        val vault = VaultPolicyGuard.validateForStorage("api_key", "api_key=abc123")
        assertTrue(vault.allowed)
        assertTrue(vault.sanitizedValue.contains("[REDACTED]"))

        val flags = FeatureFlagStore().apply { setFlag("phase1.ai_core", true) }
        assertTrue(flags.isEnabled("phase1.ai_core"))

        val store = StateStore()
        store.dispatch(OsAction.Navigate("daily"))
        store.dispatch(OsAction.SetAccessLevel(45))
        assertEquals("daily", store.state().activeRoute)
        assertEquals(45, store.state().accessLevel)

        val chain = AuditChain().apply { append("AUDIT_READY", "route=daily") }
        val boot = BootIntegrityVerifier.verifyStartup(cfg, chain, recentCrashCount = 0)
        assertTrue(boot.healthy)

        val health = SystemHealthReport(
            environment = EnvironmentType.NON_ROOT,
            offlineMode = true,
            vaultLocked = true,
            subsystems = listOf(SubsystemHealth("runtime", SubsystemState.READY, "verified"))
        )
        val guard = DeviceGuardSnapshot(
            environment = EnvironmentType.NON_ROOT,
            availableRamMb = 3072L,
            thermalState = ThermalStateLevel.NOMINAL
        )
        val snap = DiagnosticsSnapshotEngine.capture(health, guard, chain, NotesAndTasksRepository())
        assertTrue(snap.auditSummary.chainValid)
    }
}
