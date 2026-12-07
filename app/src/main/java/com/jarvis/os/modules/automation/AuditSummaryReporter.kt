package com.jarvis.os.modules.automation

import com.jarvis.os.services.security.AuditChain
import com.jarvis.os.services.security.SecretRedactor

data class AuditSummaryReport(
    val chainValid: Boolean,
    val totalEntries: Int,
    val countsByEvent: Map<String, Int>,
    val latestRedactedPreview: String
)

object AuditSummaryReporter {
    fun summarize(auditChain: AuditChain): AuditSummaryReport {
        val entries = auditChain.snapshot()
        val counts = LinkedHashMap<String, Int>()
        for (entry in entries) {
            counts[entry.eventType] = (counts[entry.eventType] ?: 0) + 1
        }
        val latest = entries.lastOrNull()
        val preview = if (latest == null) {
            "No audit events recorded."
        } else {
            SecretRedactor.redact("${latest.eventType}: ${latest.redactedDetail}")
        }
        return AuditSummaryReport(
            chainValid = auditChain.verifyChain(),
            totalEntries = entries.size,
            countsByEvent = counts,
            latestRedactedPreview = preview
        )
    }
}
