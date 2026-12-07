package com.jarvis.os.services.diagnostics

import com.jarvis.os.modules.automation.AuditSummaryReport
import com.jarvis.os.modules.automation.AuditSummaryReporter
import com.jarvis.os.modules.daily.NotesAndTasksRepository
import com.jarvis.os.services.env.DeviceGuardSnapshot
import com.jarvis.os.services.health.SystemHealthReport
import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.SecretRedactor

data class DiagnosticsSnapshot(
    val healthReport: SystemHealthReport,
    val deviceGuard: DeviceGuardSnapshot,
    val auditSummary: AuditSummaryReport,
    val openTasksCount: Int,
    val notesCount: Int,
    val redactedSummaryLine: String
)

object DiagnosticsSnapshotEngine {
    fun capture(
        healthReport: SystemHealthReport,
        deviceGuard: DeviceGuardSnapshot,
        auditChain: AuditChain,
        dailyRepo: NotesAndTasksRepository
    ): DiagnosticsSnapshot {
        val auditSummary = AuditSummaryReporter.summarize(auditChain)
        val openTasks = dailyRepo.listTasks(includeCompleted = false).size
        val notesTotal = dailyRepo.searchNotes("").size
        val rawLine = "env=${healthReport.environment.name} ram=${deviceGuard.availableRamMb}MB " +
            "thermal=${deviceGuard.thermalState.name} auditValid=${auditSummary.chainValid} " +
            "openTasks=$openTasks notes=$notesTotal"

        return DiagnosticsSnapshot(
            healthReport = healthReport,
            deviceGuard = deviceGuard,
            auditSummary = auditSummary,
            openTasksCount = openTasks,
            notesCount = notesTotal,
            redactedSummaryLine = SecretRedactor.redact(rawLine)
        )
    }
}
