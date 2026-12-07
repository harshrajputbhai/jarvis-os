package com.jarvis.os.services.runtime

import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.security.AuditChain

data class BootCheckReport(
    val healthy: Boolean,
    val safeModeRecommended: Boolean,
    val findings: List<String>
)

object BootIntegrityVerifier {
    fun verifyStartup(
        config: LocalAppConfig,
        auditChain: AuditChain,
        recentCrashCount: Int = 0
    ): BootCheckReport {
        val findings = ArrayList<String>()
        var safeMode = false

        if (recentCrashCount >= 2) {
            safeMode = true
            findings.add("Detected $recentCrashCount recent startup crashes; safe mode recommended.")
        }
        if (!auditChain.verifyChain()) {
            safeMode = true
            findings.add("Audit chain hash verification failed.")
        }
        val normalized = config.normalized()
        if (normalized.activeThemeAsset.isBlank()) {
            findings.add("Theme asset missing; fallback to dark.json required.")
        }

        return BootCheckReport(
            healthy = findings.isEmpty(),
            safeModeRecommended = safeMode,
            findings = findings
        )
    }
}
