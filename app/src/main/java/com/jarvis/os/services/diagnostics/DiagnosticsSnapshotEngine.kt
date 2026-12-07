package com.jarvis.os.services.diagnostics

import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.health.SubsystemState
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.SecretRedactor

data class AuditSummaryReport(
    val totalEntries: Int,
    val chainValid: Boolean,
    val latestEvent: String
)

data class DiagnosticsSnapshot(
    val environmentName: String,
    val availableRamMb: Long,
    val thermalStateName: String,
    val notesCount: Int,
    val openTasksCount: Int,
    val readySubsystemsCount: Int,
    val totalSubsystemsCount: Int,
    val auditSummary: AuditSummaryReport,
    val redactedSummaryLine: String
)

object AuditSummaryReporter {
    fun summarize(chain: AuditChain): AuditSummaryReport {
        val list = chain.snapshot()
        val latest = list.lastOrNull()
        return AuditSummaryReport(
            totalEntries = list.size,
            chainValid = chain.verifyChain(),
            latestEvent = latest?.eventType ?: "NONE"
        )
    }
}

object DiagnosticsSnapshotEngine {
    fun capture(
        health: SystemHealthReport,
        guard: DeviceGuardSnapshot,
        auditChain: AuditChain,
        dailyRepo: NotesAndTasksRepository
    ): DiagnosticsSnapshot {
        val auditSummary = AuditSummaryReporter.summarize(auditChain)
        val notesCount = dailyRepo.searchNotes("").size
        val openTasksCount = dailyRepo.listTasks(includeCompleted = false).size
        val readyCount = health.subsystems.count { it.state == SubsystemState.READY }
        val totalSubs = health.subsystems.size

        val rawLine = "Env=${health.environment.name} | RAM=${guard.availableRamMb}MB | " +
            "Thermal=${guard.thermalState.name} | Subs=$readyCount/$totalSubs | " +
            "Notes=$notesCount OpenTasks=$openTasksCount | " +
            "Audit=${auditSummary.totalEntries} (valid=${auditSummary.chainValid}, last=${auditSummary.latestEvent})"

        return DiagnosticsSnapshot(
            environmentName = health.environment.name,
            availableRamMb = guard.availableRamMb,
            thermalStateName = guard.thermalState.name,
            notesCount = notesCount,
            openTasksCount = openTasksCount,
            readySubsystemsCount = readyCount,
            totalSubsystemsCount = totalSubs,
            auditSummary = auditSummary,
            redactedSummaryLine = SecretRedactor.redact(rawLine)
        )
    }
}
