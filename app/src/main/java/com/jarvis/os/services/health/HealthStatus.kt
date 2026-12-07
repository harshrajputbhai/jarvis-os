package com.jarvis.os.services.health

import com.jarvis.os.services.env.EnvironmentType

enum class SubsystemState {
    READY,
    DEGRADED,
    LOCKED,
    UNAVAILABLE
}

data class SubsystemHealth(
    val name: String,
    val state: SubsystemState,
    val summary: String
)

data class SystemHealthReport(
    val environment: EnvironmentType,
    val offlineMode: Boolean,
    val vaultLocked: Boolean,
    val subsystems: List<SubsystemHealth>
) {
    fun allCoreHealthy(): Boolean =
        subsystems.none { it.state == SubsystemState.UNAVAILABLE }
}
