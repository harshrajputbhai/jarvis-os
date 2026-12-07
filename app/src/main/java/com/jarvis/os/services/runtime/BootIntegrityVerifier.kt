package com.jarvis.os.services.runtime

import com.jarvis.os.services.config.LocalAppConfig
import com.jarvis.os.services.security.AuditChain

data class BootIntegrityReport(
    val healthy: Boolean,
    val findings: List<String>
)

object BootIntegrityVerifier {
    fun verifyStartup(
        config: LocalAppConfig,
        auditChain: AuditChain,
        recentCrashCount: Int = 0
    ): BootIntegrityReport {
        val issues = ArrayList<String>()
        val normalized = config.normalized()
        if (normalized.autoLockSeconds < 15) {
            issues.add("Auto-lock interval below minimum safety floor")
        }
        if (!auditChain.verifyChain()) {
            issues.add("Audit chain hash verification failed")
        }
        if (recentCrashCount >= 3) {
            issues.add("Repeated recent crashes detected ($recentCrashCount)")
        }
        return BootIntegrityReport(
            healthy = issues.isEmpty(),
            findings = issues
        )
    }
}
